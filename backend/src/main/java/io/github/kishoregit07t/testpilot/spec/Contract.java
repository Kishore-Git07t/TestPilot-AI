package io.github.kishoregit07t.testpilot.spec;

import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

public record Contract(String version, List<Operation> operations) {
    public record Operation(String method, String path, List<JsonNode> parameters,
                            JsonNode requestSchema, boolean secured, Map<Integer, JsonNode> responses) {
        public String source(int status) {
            return "#/paths/" + path.replace("~", "~0").replace("/", "~1")
                    + "/" + method.toLowerCase(java.util.Locale.ROOT) + "/responses/" + status;
        }
    }
}
