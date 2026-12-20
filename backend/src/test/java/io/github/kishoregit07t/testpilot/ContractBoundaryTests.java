package io.github.kishoregit07t.testpilot;

import io.github.kishoregit07t.testpilot.execution.ExecutionService;
import io.github.kishoregit07t.testpilot.execution.SessionRuns;
import io.github.kishoregit07t.testpilot.spec.ContractParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;

class ContractBoundaryTests {
    private final ContractParser parser = new ContractParser();

    @Test
    void removesFreeTextWhileKeepingNamedProperties() throws IOException {
        var text = new String(PlanningTests.sample(), StandardCharsets.UTF_8)
                .replace("                  name:", "                  example:")
                .replace("Notebook", "SYNTHETIC_MARKER");
        String serialized = new JsonMapper().writeValueAsString(parser.parse(text.getBytes(StandardCharsets.UTF_8)));
        assertFalse(serialized.contains("SYNTHETIC_MARKER"));
        assertTrue(serialized.contains("\"example\":{\"type\":\"string\"}"));
    }

    @Test
    void incompatibleMediaCannotBeVerifiedAsAStatusOnlyPass() throws IOException {
        String yaml = new String(PlanningTests.sample(), StandardCharsets.UTF_8);
        var engine = new ExecutionService(new SessionRuns());
        var response = EngineTests.sample(yaml.replace("application/json", "application/xml"));
        var run = engine.execute(response, ExecutionService.Target.LOCAL);
        assertTrue(run.findings().stream().allMatch(f -> f.verdict().equals("UNVERIFIED")));
        var request = EngineTests.sample(yaml.replace("operationId: getItem",
                "requestBody: {content: {application/xml: {}}}"));
        var denied = engine.execute(request, ExecutionService.Target.LOCAL);
        assertTrue(denied.findings().stream().allMatch(f -> f.verdict().equals("BLOCKED") && f.actual() == null));
    }

    @Test
    void rejectsDuplicateJsonKeysAndExcessiveReferenceExpansion() {
        assertThrows(IllegalArgumentException.class, () -> parser.parse("""
                {"openapi":"3.0.0","paths":{},"paths":{"/a":{"get":{"responses":{"200":{}}}}}}
                """.getBytes(StandardCharsets.UTF_8)));
        var yaml = new StringBuilder("openapi: 3.0.3\ncomponents:\n  schemas:\n    Data:\n      type: string\n      enum: [")
                .append("a".repeat(12000)).append("]\npaths:\n");
        for (int i = 0; i < 60; i++) {
            yaml.append("  /").append(i).append(":\n    get:\n      responses:\n")
                    .append("        '200': {content: {application/json: {schema: {$ref: '#/components/schemas/Data'}}}}\n");
        }
        assertThrows(IllegalArgumentException.class, () -> parser.parse(yaml.toString().getBytes(StandardCharsets.UTF_8)));
    }
}
