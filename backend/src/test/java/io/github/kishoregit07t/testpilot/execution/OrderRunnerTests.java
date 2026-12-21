package io.github.kishoregit07t.testpilot.execution;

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
        var stale = OrderRunner.check(plan, 5, 200, "application/json", OrderPlan.REPLACEMENT, 1);
        assertEquals("MATCH", stale.schema());
        assertEquals("FAIL", stale.verdict());
        assertEquals("Unexpected order state", stale.reason());
        assertEquals("", stale.body());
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
