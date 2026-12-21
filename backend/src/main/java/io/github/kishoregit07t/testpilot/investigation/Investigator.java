package io.github.kishoregit07t.testpilot.investigation;

import io.github.kishoregit07t.testpilot.execution.Run;
import io.github.kishoregit07t.testpilot.execution.OrderPlan;
import io.github.kishoregit07t.testpilot.planning.LocalModel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

@Service
public class Investigator {
    public record Evidence(String tool, String fact) {}
    public record Report(UUID runId, int index, List<Evidence> evidence, String hypothesis, String nextCheck) {}
    private final LocalModel model;

    public Investigator(LocalModel model) {
        this.model = model;
    }

    public Report investigate(Run run, int index) {
        if (OrderPlan.TARGET.equals(run.target())) {
            throw new IllegalArgumentException();
        }
        if (index < 0 || index >= run.findings().size()) throw new IllegalArgumentException();
        var finding = run.findings().get(index);
        if (!"FAIL".equals(finding.verdict())) throw new IllegalArgumentException();
        var tools = new ArrayList<>(List.of("inspect_status", "inspect_schema"));
        var evidence = new ArrayList<Evidence>();
        // One call per available tool. Never pass the upload, body, URLs, headers or model prose back in.
        for (int step = 0; step < 2; step++) {
            String prompt = "Investigate a failed GET of a local item. Choose one remaining tool from " +
                    tools + ". Return a JSON tool call. Evidence so far " + evidence;
            var action = model.generate(prompt, """
                    {"type":"object","properties":{"tool":{"type":"string","enum":["%s"]}},
                     "required":["tool"],"additionalProperties":false}
                    """.formatted(String.join("\",\"", tools)));
            String tool = action.path("tool").asString("");
            if (action.size() != 1 || !tools.remove(tool)) throw new IllegalArgumentException();
            String fact = switch (tool) {
                case "inspect_status" -> "Expected HTTP " + finding.scenario().expected() +
                        ", received HTTP " + finding.actual();
                case "inspect_schema" -> "Response schema check " + finding.schema();
                default -> throw new IllegalArgumentException();
            };
            evidence.add(new Evidence(tool, fact));
        }
        var answer = model.generate("A local GET item test failed. Verified evidence " + evidence +
                ". Suggest one possible server-side cause and one specific developer check. " +
                "Use one short sentence per field. Never claim certainty. Return JSON.", """
                {"type":"object","properties":{"hypothesis":{"type":"string"},"nextCheck":{"type":"string"}},
                 "required":["hypothesis","nextCheck"],"additionalProperties":false}
                """);
        if (answer.size() != 2) throw new IllegalStateException();
        return new Report(run.id(), index, List.copyOf(evidence), text(answer, "hypothesis"), text(answer, "nextCheck"));
    }

    private String text(JsonNode answer, String field) {
        var value = answer.path(field);
        if (!value.isString() || value.asString().isBlank() || value.asString().length() > 600)
            throw new IllegalStateException();
        return value.asString().strip();
    }
}
