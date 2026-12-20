package io.github.kishoregit07t.testpilot;

import io.github.kishoregit07t.testpilot.execution.*;
import io.github.kishoregit07t.testpilot.investigation.Investigator;
import io.github.kishoregit07t.testpilot.planning.LocalModel;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

class InvestigationTests {
    static Run broken() throws IOException {
        var project = EngineTests.sample(new String(PlanningTests.sample()));
        return new ExecutionService(new SessionRuns()).execute(project, ExecutionService.Target.LOCAL_DEFECT);
    }

    private static class Script extends LocalModel {
        private final List<String> outputs;
        private final List<String> prompts = new ArrayList<>();

        Script(String... outputs) { this.outputs = List.of(outputs); }

        @Override public JsonNode generate(String prompt, String format) {
            prompts.add(prompt);
            return new JsonMapper().readTree(outputs.get(prompts.size() - 1));
        }
    }

    @Test
    void observesBothToolsWithoutRevealingBodyOrChangingVerdict() throws IOException {
        var model = new Script("""
                {"tool":"inspect_status"}""", """
                {"tool":"inspect_schema"}""", """
                {"hypothesis":"Possible routing error","nextCheck":"Check missing-item mapping"}""");
        var run = broken();
        var report = new Investigator(model).investigate(run, 1);
        assertEquals(3, model.prompts.size());
        assertTrue(model.prompts.get(1).contains("received HTTP 200"));
        assertTrue(model.prompts.get(2).contains("schema check MATCH"));
        assertFalse(model.prompts.stream().anyMatch(s -> s.contains("Item not found") || s.contains("application/json")));
        assertEquals(2, report.evidence().size());
        assertEquals("Possible routing error", report.hypothesis());
        assertEquals("FAIL", run.findings().getLast().verdict());
    }

    @Test
    void rejectsUnauthorizedActionsReplaysAndPassingCases() throws IOException {
        var run = broken();
        String inspect = "{\"tool\":\"inspect_schema\"}";
        for (var denied : List.of("{\"tool\":\"send_request\"}", inspect,
                "{\"tool\":\"inspect_status\",\"url\":\"ignored\"}")) {
            var model = new Script(inspect, denied);
            var investigator = new Investigator(model);
            assertThrows(IllegalArgumentException.class, () -> investigator.investigate(run, 0));
            assertTrue(model.prompts.isEmpty());
            assertThrows(IllegalArgumentException.class, () -> investigator.investigate(run, 1));
            assertEquals(2, model.prompts.size());
        }
    }
}
