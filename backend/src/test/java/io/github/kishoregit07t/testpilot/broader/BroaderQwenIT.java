package io.github.kishoregit07t.testpilot.broader;

import io.github.kishoregit07t.testpilot.planning.LocalModel;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import static org.junit.jupiter.api.Assertions.*;

/** Opt-in experiment. A wrong suggestion counts against accuracy and cannot select a request. */
class BroaderQwenIT {
    private static final String FORMAT = """
            {"type":"object","additionalProperties":false,"required":["positive","negative"],
             "properties":{
               "positive":{"type":"object","additionalProperties":false,"required":["input","status"],
                 "properties":{"input":{"type":"integer"},"status":{"type":"integer"}}},
               "negative":{"type":"object","additionalProperties":false,"required":["input","status"],
                 "properties":{"input":{"type":"integer"},"status":{"type":"integer"}}}
             }}
            """;

    @Test
    void scoreTwoRoundsOfLocalProposals() throws Exception {
        var examples = new ApiExamples();
        var model = new LocalModel();
        int proposed = 0, accepted = 0, stable = 0;
        for (var pair : ApiExamples.PAIRS) {
            var op = examples.operation(pair.positive().call());
            assertEquals(op, examples.operation(pair.negative().call()));
            // Only fixture-owned instructions, the verb and documented status numbers enter the prompt.
            String prompt = "Generate a positive success case and a negative error case for HTTP " + op.method()
                    + ". " + pair.task() + " Choose the appropriate input number and expected HTTP status for each."
                    + " Documented statuses " + op.responses().keySet().stream().sorted().toList()
                    + ". Return numbers only in the JSON fields.";
            Set<JsonNode> plans = new HashSet<>();
            int correct = 0;
            for (int round = 0; round < 2; round++) {
                var plan = model.generate(prompt, FORMAT);
                plans.add(plan);
                proposed += 2;
                if (plan == null || !plan.isObject() || plan.size() != 2
                        || !plan.has("positive") || !plan.has("negative")) continue;
                if (pair.positive().accepts(plan.get("positive"), 1)) {
                    examples.replay(pair.positive());
                    correct++;
                }
                if (pair.negative().accepts(plan.get("negative"), 2)) {
                    examples.replay(pair.negative());
                    correct++;
                }
            }
            if (plans.size() == 1) stable++;
            System.out.printf("Qwen %s %s accepted=%d/4 distinctPlans=%d%n",
                    op.method(), op.path(), correct, plans.size());
            accepted += correct;
        }
        System.out.printf("Qwen accepted=%d/%d quarantined=%d repeatable=%d/%d%n",
                accepted, proposed, proposed - accepted, stable, ApiExamples.PAIRS.size());
        assertEquals(24, proposed);
        assertEquals(proposed, accepted, "Review quarantined proposals against the local baseline");
        assertEquals(ApiExamples.PAIRS.size(), stable, "Plans changed between rounds");
    }
}
