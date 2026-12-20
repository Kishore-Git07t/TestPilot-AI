package io.github.kishoregit07t.testpilot.planning;

import io.github.kishoregit07t.testpilot.spec.Contract.Operation;
import java.util.List;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

@Service
public class Planner {
    public record Scenario(String category, int input, int expected, String source, String origin, String review) {}
    private final LocalModel model;

    public Planner(LocalModel model) {
        this.model = model;
    }

    public List<Scenario> plan(Operation op, boolean ai) {
        if (!ai) return List.of(validate(op, "positive", 1, 200, "fixture"),
                validate(op, "negative", 2, 404, "fixture"));
        // No descriptions, examples, arbitrary paths, headers or payloads enter the model.
        String prompt = "Generate two JSON API test cases. Method " + op.method() +
                ". Documented status codes " + op.responses().keySet().stream().sorted().toList() +
                ". The local items fixture has integer ID 1 present and ID 2 absent. " +
                "Positive case reads the present ID. Negative case reads the missing ID. " +
                "Choose the appropriate documented HTTP status for each. Return input and status as numbers.";
        var output = model.generate(prompt, """
                {"type":"object","properties":{
                  "positive":{"type":"object","properties":{"input":{"type":"integer"},"status":{"type":"integer"}},
                              "required":["input","status"]},
                  "negative":{"type":"object","properties":{"input":{"type":"integer"},"status":{"type":"integer"}},
                              "required":["input","status"]}},
                  "required":["positive","negative"]}
                """);
        if (output == null || output.size() != 2) throw new IllegalStateException("Invalid suggestion");
        return List.of(proposal(op, output, "positive"), proposal(op, output, "negative"));
    }

    private Scenario proposal(Operation op, JsonNode output, String category) {
        var node = output.path(category);
        if (!node.path("input").isInt() || !node.path("status").isInt() || node.size() != 2) {
            throw new IllegalStateException("Invalid suggestion");
        }
        return validate(op, category, node.get("input").intValue(), node.get("status").intValue(), "qwen2.5:1.5b");
    }

    private Scenario validate(Operation op, String category, int id, int expected, String origin) {
        boolean documented = op.responses().containsKey(expected);
        boolean matches = category.equals("positive") ? id == 1 && expected == 200 : id == 2 && expected == 404;
        String review = !documented ? "Undocumented status" : !matches ? "Unverified fixture assumption"
                : !supports(op) ? "Outside the approved fixture" : "";
        return new Scenario(category, id, expected, documented ? op.source(expected) : "", origin, review);
    }

    public static boolean supports(Operation op) {
        if (!op.method().equals("GET") || !op.path().equals("/items/{id}") || op.secured()
                || !op.requestSchema().isNull() || op.parameters().size() != 1) return false;
        var p = op.parameters().getFirst();
        var schema = p.has("schema") ? p.get("schema") : p;
        return schema.properties().stream().allMatch(e -> List.of("type","format","description","example","name","in","required").contains(e.getKey()))
                && "id".equals(p.path("name").asString("")) && "path".equals(p.path("in").asString(""))
                && p.path("required").asBoolean(false) && "integer".equals(schema.path("type").asString(""));
    }
}
