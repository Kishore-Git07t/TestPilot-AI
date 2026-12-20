package io.github.kishoregit07t.testpilot.spec;

import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.events.AliasEvent;
import org.yaml.snakeyaml.events.NodeEvent;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.NullNode;
import tools.jackson.databind.node.ObjectNode;

@Component
public class ContractParser {
    public static final int MAX_BYTES = 256 * 1024;
    private static final Set<String> VERBS = Set.of("get","post","put","patch","delete","head","options","trace");
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();

    public Contract parse(byte[] bytes) {
        require(bytes.length > 0 && bytes.length <= MAX_BYTES);
        try {
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString().strip();
            JsonNode root = text.startsWith("{") ? JSON.readTree(text) : readYaml(text);
            inspect(root, 0, new int[]{12000});
            stripAnnotations(root, false);
            String version = root.path("openapi").asString(root.path("swagger").asString(""));
            require(version.matches("3\\.[01]\\.\\d+|2\\.0"));
            JsonNode paths = root.path("paths");
            require(paths.isObject());
            var operations = new ArrayList<Contract.Operation>();
            int remainingBytes = MAX_BYTES * 2;
            for (var entry : paths.properties()) {
                String path = entry.getKey();
                if (path.startsWith("x-")) continue;
                require(path.startsWith("/") && path.length() <= 256 && !path.contains("?"));
                var item = entry.getValue();
                require(item.isObject());
                for (var field : item.properties()) {
                    if (!VERBS.contains(field.getKey())) continue;
                    require(operations.size() < 64);
                    var operation = operation(path, field.getKey(), item, field.getValue(), root);
                    // Bound amplification from shared parameters and repeated local schema pointers.
                    remainingBytes -= JSON.writeValueAsBytes(operation).length;
                    require(remainingBytes >= 0);
                    operations.add(operation);
                }
            }
            require(!operations.isEmpty());
            return new Contract(version, List.copyOf(operations));
        } catch (Exception ex) {
            throw new IllegalArgumentException("Invalid or unsupported contract");
        }
    }

    // Do not keep free-form example payloads or defaults in the workspace.
    // Preserve field names such as properties.example and definitions.description.
    private void stripAnnotations(JsonNode node, boolean dictionary) {
        if (node instanceof ObjectNode object) {
            if (!dictionary) {
                for (String key : List.of("description", "example", "examples", "default", "title", "externalDocs")) {
                    object.remove(key);
                }
            }
            for (var entry : object.properties()) {
                boolean names = !dictionary && Set.of("properties", "definitions", "schemas", "paths", "responses")
                        .contains(entry.getKey());
                stripAnnotations(entry.getValue(), names);
            }
        } else if (node.isArray()) {
            for (var child : node) stripAnnotations(child, false);
        }
    }

    private JsonNode readYaml(String text) {
        var options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        options.setNestingDepthLimit(32);
        options.setMaxAliasesForCollections(0);
        var yaml = new Yaml(new SafeConstructor(options));
        int events = 0;
        for (var event : yaml.parse(new StringReader(text))) {
            require(++events <= 24000 && !(event instanceof AliasEvent)
                    && !(event instanceof NodeEvent n && n.getAnchor() != null));
        }
        Object data = yaml.load(text);
        return JSON.valueToTree(data);
    }

    private void inspect(JsonNode node, int depth, int[] remaining) {
        require(depth <= 32 && --remaining[0] >= 0);
        if (node.isObject()) {
            for (var field : node.properties()) {
                String key = field.getKey();
                require(key.length() <= 256 && !key.equals("$dynamicRef"));
                // Never fetch references. Schema pointers are resolved against this document only.
                if (key.equals("$ref")) {
                    require(field.getValue().asString("").matches("#/(components/schemas|definitions)/[A-Za-z0-9_.-]+"));
                }
                inspect(field.getValue(), depth + 1, remaining);
            }
        } else if (node.isArray()) {
            for (var child : node) inspect(child, depth + 1, remaining);
        }
    }

    private Contract.Operation operation(String path, String verb, JsonNode item, JsonNode op, JsonNode root) {
        require(op.isObject() && op.path("responses").isObject() && !op.path("responses").isEmpty());
        var params = new LinkedHashMap<String, JsonNode>();
        var request = schema(op.path("requestBody"), root);
        if (op.has("requestBody")) require(!request.isNull());
        for (var owner : List.of(item, op)) {
            if (!owner.has("parameters")) continue;
            require(owner.get("parameters").isArray());
            for (var p : owner.get("parameters")) {
                require(p.path("name").isString() && p.path("in").isString());
                params.put(p.get("in").asString() + ":" + p.get("name").asString(), p);
                if ("body".equals(p.get("in").asString())) request = schema(p, root);
            }
        }
        var responses = new LinkedHashMap<Integer, JsonNode>();
        require(op.get("responses").size() <= 16);
        for (var response : op.get("responses").properties()) {
            require(response.getValue().isObject());
            if (response.getKey().matches("[1-5][0-9]{2}")) {
                responses.put(Integer.parseInt(response.getKey()), schema(response.getValue(), root));
            }
        }
        var security = op.has("security") ? op.get("security") : root.path("security");
        require(security.isMissingNode() || security.isArray());
        return new Contract.Operation(verb.toUpperCase(Locale.ROOT), path, List.copyOf(params.values()),
                request, !security.isMissingNode() && !security.isEmpty(), Map.copyOf(responses));
    }

    private JsonNode schema(JsonNode owner, JsonNode root) {
        require(!owner.has("$ref"));
        if (owner.has("content") && !owner.path("content").has("application/json")) {
            // An explicit non-JSON representation cannot be checked by the JSON runner.
            return JSON.createObjectNode().put("unsupportedMedia", true);
        }
        JsonNode s = owner.has("schema") ? owner.get("schema")
                : owner.path("content").path("application/json").path("schema");
        if (s.isMissingNode()) return NullNode.getInstance();
        if (s.has("$ref")) {
            require(s.size() == 1);
            s = root.at(s.get("$ref").asString().substring(1));
        }
        require(s.isObject() && !s.has("$ref"));
        return s;
    }

    private static void require(boolean valid) {
        if (!valid) throw new IllegalArgumentException("Invalid or unsupported contract");
    }
}
