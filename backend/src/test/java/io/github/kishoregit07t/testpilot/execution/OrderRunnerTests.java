package io.github.kishoregit07t.testpilot.execution;

import io.github.kishoregit07t.testpilot.assertion.SchemaCheck;
import io.github.kishoregit07t.testpilot.project.Projects;
import io.github.kishoregit07t.testpilot.spec.ContractParser;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(20)
class OrderRunnerTests {
    @Test
    void expiredReplacedOrChangedReviewsCannotRun() throws Exception {
        var plan = new OrderPlan(new ContractParser());
        var projects = new Projects();
        var demo = projects.createOrders(plan);
        var second = projects.createOrders(plan);
        var clock = new AtomicLong();
        var runs = new SessionRuns();
        var reviews = new OrderReviews(plan, new ExecutionService(runs), clock::get);
        String replaced = "approve:" + reviews.review(demo);
        String current = "approve:" + reviews.review(demo);
        assertThrows(IllegalArgumentException.class, () -> reviews.confirm(demo, replaced));
        assertThrows(IllegalArgumentException.class, () -> reviews.confirm(second, current));
        var altered = projects.planned(demo, 0, List.of());
        assertThrows(IllegalArgumentException.class, () -> reviews.confirm(altered, current));
        clock.set(Duration.ofMinutes(2).toNanos());
        assertThrows(IllegalArgumentException.class, () -> reviews.confirm(demo, current));
        assertTrue(runs.list(demo.id()).isEmpty());
        assertTrue(runs.list(second.id()).isEmpty());
    }

    @Test
    void schemaValidButStaleOrderFailsReadBack() throws Exception {
        var plan = new OrderPlan(new ContractParser());
        var stale = OrderRunner.check(plan, 7, 200, "application/json", OrderPlan.REPLACEMENT, 1);
        assertEquals("MATCH", stale.schema());
        assertEquals("FAIL", stale.verdict());
        assertEquals("Unexpected order state", stale.reason());
        assertEquals("", stale.body());
    }

    @Test
    void onlyMissingLinesViolatesTheRequestContractAndDuplicateHasDifferentLines() throws Exception {
        var plan = new OrderPlan(new ContractParser());
        var json = new JsonMapper();
        for (var step : OrderPlan.STEPS) {
            if (step.body().isEmpty()) continue;
            var value = json.readTree(step.body());
            var result = SchemaCheck.check(plan.operation(step).requestSchema(), value);
            if (step.expected() == 400) {
                assertFalse(value.has("lines"));
                assertEquals(SchemaCheck.Result.MISMATCH, result);
            } else {
                assertEquals(SchemaCheck.Result.MATCH, result);
            }
        }
        var created = json.readTree(OrderPlan.STEPS.get(1).body());
        var duplicate = json.readTree(OrderPlan.STEPS.get(2).body());
        assertEquals(created.get("id"), duplicate.get("id"));
        assertNotEquals(created.get("lines"), duplicate.get("lines"));
        var overwritten = OrderRunner.check(plan, 3, 200, "application/json", duplicate.toString(), 1);
        assertEquals("FAIL", overwritten.verdict());
        assertEquals("Unexpected order state", overwritten.reason());
    }

    @Test
    void allFiveRejectionsRequireTheDocumentedStatusAndErrorSchema() throws Exception {
        var plan = new OrderPlan(new ContractParser());
        var sources = List.of("~1orders/post/responses/400", "~1orders/post/responses/409",
                "~1orders~1{id}/put/responses/404", "~1orders~1{id}/patch/responses/404",
                "~1orders~1{id}/delete/responses/404");
        int index = 0;
        for (int i : List.of(0, 2, 9, 10, 11)) {
            var scenario = plan.scenarios().get(i);
            assertEquals("#/paths/" + sources.get(index++), scenario.source());
            int status = scenario.expected();
            var wrong = OrderRunner.check(plan, i, 200, "application/json", "{\"message\":\"error\"}", 1);
            assertEquals("FAIL", wrong.verdict());
            assertEquals("Status differs", wrong.reason());
            for (String body : List.of("{}", "{\"message\":123}", "{\"message\":\"error\",\"extra\":true}")) {
                var invalid = OrderRunner.check(plan, i, status, "application/json", body, 1);
                assertEquals("FAIL", invalid.verdict());
                assertEquals("MISMATCH", invalid.schema());
                assertEquals("", invalid.body());
            }
        }
    }

    @Test
    void fixedBudgetAndFreshStateForEachServer() throws IOException, InterruptedException {
        for (int repeat = 0; repeat < 2; repeat++) {
            try (var fixture = new OrderFixture()) {
                for (var step : OrderPlan.STEPS) assertEquals(step.expected(), fixture.sendNext().statusCode());
                assertThrows(IllegalStateException.class, fixture::sendNext);
            }
        }
    }

    @Test
    void demoPlanSurvivesWorkspaceSerialization() throws Exception {
        var plan = new OrderPlan(new ContractParser());
        var project = new Projects().createOrders(plan);
        var json = new JsonMapper();
        assertTrue(plan.matches(json.readValue(json.writeValueAsBytes(project), Projects.Project.class)));
    }
}
