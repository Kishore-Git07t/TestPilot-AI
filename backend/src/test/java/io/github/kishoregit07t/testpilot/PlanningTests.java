package io.github.kishoregit07t.testpilot;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import io.github.kishoregit07t.testpilot.planning.LocalModel;
import io.github.kishoregit07t.testpilot.planning.Planner;
import io.github.kishoregit07t.testpilot.project.Projects;
import io.github.kishoregit07t.testpilot.spec.ContractParser;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

class PlanningTests {
    private final ContractParser parser = new ContractParser();

    static byte[] sample() throws IOException {
        return Files.readAllBytes(Path.of("src/test/resources/contracts/items.yaml"));
    }

    @Test
    void jsonAndYamlAgree() throws IOException {
        var yaml = sample();
        var data = new Yaml().load(new String(yaml, StandardCharsets.UTF_8));
        assertEquals(parser.parse(yaml), parser.parse(new JsonMapper().writeValueAsBytes(data)));
    }

    @Test
    void extractsSwaggerSecurityHeadersAndSchemas() {
        var contract = parser.parse("""
                {"swagger":"2.0","security":[{"key":[]}],"paths":{"/widgets":{
                 "post":{"parameters":[{"name":"x","in":"header","type":"string"},
                 {"in":"body","name":"input","schema":{"type":"object"}}],
                 "responses":{"201":{"schema":{"$ref":"#/definitions/Widget"}}}}}},
                 "definitions":{"Widget":{"type":"integer","minimum":2}}}
                """.getBytes());
        var op = contract.operations().getFirst();
        assertTrue(op.secured());
        assertEquals(2, op.parameters().size());
        assertEquals("object", op.requestSchema().get("type").asString());
        assertEquals(2, op.responses().get(201).get("minimum").intValue());
        assertFalse(Planner.supports(op));
    }

    @Test
    void rejectsUnsafeOrMalformedDocuments() throws IOException {
        String text = new String(sample(), StandardCharsets.UTF_8);
        for (String bad : List.of("{}", "{bad", text + "\nopenapi: 3.0.1", text + "\nx: &x [*x]",
                text + "\nx: {$ref: 'https://example.invalid/x'}", text + "\nx: {$ref: 'file:///x'}",
                text + "\nx: " + "[".repeat(64) + "]".repeat(64))) {
            assertThrows(IllegalArgumentException.class, () -> parser.parse(bad.getBytes()));
        }
        assertThrows(IllegalArgumentException.class, () -> parser.parse(new byte[ContractParser.MAX_BYTES + 1]));
    }

    @Test
    void retainsValidCasesAndQuarantinesUnsupportedSuggestions() throws IOException {
        var projectStore = new Projects();
        var project = projectStore.create("Example", parser.parse(sample()));
        var op = project.contract().operations().getFirst();
        var planner = new Planner(new LocalModel() {
            @Override public JsonNode generate(String prompt, String format) {
                assertFalse(prompt.contains("Notebook"));
                return new JsonMapper().readTree("""
                        {"positive":{"input":1,"status":201},"negative":{"input":1,"status":404}}
                        """);
            }
        });
        var cases = planner.plan(op, false);
        projectStore.planned(project, 0, cases);
        assertEquals(cases, projectStore.get(project.id()).scenarios());
        assertTrue(cases.stream().allMatch(c -> c.review().isEmpty() && c.source().endsWith("/" + c.expected())));
        var bad = planner.plan(op, true);
        assertTrue(bad.stream().noneMatch(c -> c.review().isEmpty()));
        assertTrue(bad.getFirst().source().isEmpty());
    }
}
