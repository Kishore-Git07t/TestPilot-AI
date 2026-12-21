package io.github.kishoregit07t.testpilot.execution;

import io.github.kishoregit07t.testpilot.assertion.ResponseCheck;
import io.github.kishoregit07t.testpilot.execution.Run.Finding;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.json.JsonMapper;

/** Each successful GET must reflect the last write. Stop on any unsuccessful prerequisite. */
final class OrderRunner {
    private static final JsonMapper JSON = new JsonMapper();

    static List<Finding> execute(OrderPlan plan) throws IOException, InterruptedException {
        var findings = new ArrayList<Finding>();
        try (var fixture = new OrderFixture()) {
            boolean stopped = false;
            for (int i = 0; i < OrderPlan.STEPS.size(); i++) {
                var scenario = plan.scenarios().get(i);
                if (stopped) {
                    findings.add(new Finding(scenario, null, "", "", 0, "NOT_RUN", "BLOCKED", "Earlier step failed"));
                    continue;
                }
                long start = System.nanoTime();
                try {
                    var response = fixture.sendNext();
                    String media = response.headers().firstValue("Content-Type").orElse("");
                    findings.add(check(plan, i, response.statusCode(), media, response.body(), elapsed(start)));
                } catch (IOException failed) {
                    findings.add(new Finding(scenario, null, "", "", elapsed(start), "NOT_RUN",
                            "EXECUTION_ERROR", "Local order request incomplete"));
                }
                stopped = !findings.getLast().verdict().equals("PASS");
            }
        }
        return List.copyOf(findings);
    }

    static Finding check(OrderPlan plan, int index, int status, String media, String body, long micros) {
        var step = OrderPlan.STEPS.get(index);
        var check = ResponseCheck.evaluate(plan.operation(step), step.expected(), status, media, body);
        String expectedBody = switch (index) {
            case 0, 1 -> OrderPlan.INITIAL;
            case 2, 3 -> OrderPlan.REPLACEMENT;
            case 4, 5 -> OrderPlan.SHIPPED;
            default -> null;
        };
        if ("PASS".equals(check.verdict()) && expectedBody != null) {
            boolean matches = JSON.readTree(expectedBody).equals(JSON.readTree(body));
            check = new ResponseCheck(check.schema(), matches ? "PASS" : "FAIL",
                    matches ? "Order matches the expected state" : "Unexpected order state");
        }
        return new Finding(plan.scenarios().get(index), status, media, check.verdict().equals("PASS") ? body : "",
                micros, check.schema(), check.verdict(), check.reason());
    }

    private static long elapsed(long start) {
        return (System.nanoTime() - start) / 1000;
    }
}
