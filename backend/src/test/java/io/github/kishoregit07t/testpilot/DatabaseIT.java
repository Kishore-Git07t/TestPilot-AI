package io.github.kishoregit07t.testpilot;

import io.github.kishoregit07t.testpilot.execution.ExecutionService;
import io.github.kishoregit07t.testpilot.execution.OrderPlan;
import io.github.kishoregit07t.testpilot.execution.OrderReviews;
import io.github.kishoregit07t.testpilot.planning.Planner;
import io.github.kishoregit07t.testpilot.project.PostgresWorkspace;
import io.github.kishoregit07t.testpilot.spec.ContractParser;
import java.util.NoSuchElementException;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

class DatabaseIT {
    @Test
    void savedOrdersRemainReviewableAfterReconnect() throws Exception {
        assertEquals("disposable", System.getenv("TESTPILOT_DB_TEST"));
        var env = new StandardEnvironment();
        var store = new PostgresWorkspace(env);
        var plan = new OrderPlan(new ContractParser());
        var demo = store.createOrders(plan);
        try {
            var reopened = new PostgresWorkspace(env);
            var project = reopened.get(demo.id());
            assertTrue(plan.matches(project));
            var reviews = new OrderReviews(plan, new ExecutionService(reopened));
            var run = reviews.confirm(project, "approve:" + reviews.review(project));
            assertEquals(13, run.findings().size());
            assertTrue(run.findings().stream().allMatch(f -> f.verdict().equals("PASS")));
            assertEquals(run, store.get(demo.id(), run.id()));
        } finally {
            store.delete(demo.id());
        }
        assertTrue(store.list(demo.id()).isEmpty());
    }

    @Test
    void authenticatedWorkspaceSurvivesApplicationRestart() throws Exception {
        assertEquals("disposable", System.getenv("TESTPILOT_DB_TEST"));
        var json = new JsonMapper();
        var key = System.getenv("TESTPILOT_ACCESS_KEY");
        String project = null;
        for (int pass = 0; pass < 2; pass++) {
            try (var context = new SpringApplicationBuilder(TestPilotApplication.class)
                    .profiles("postgres").run("--server.port=0");
                 var client = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).build()) {
                int port = ((WebServerApplicationContext) context).getWebServer().getPort();
                String base = "http://127.0.0.1:" + port + "/api/projects";
                var request = HttpRequest.newBuilder(URI.create(base));
                assertEquals(401, client.send(request.build(), HttpResponse.BodyHandlers.discarding()).statusCode());
                request.header("X-Workspace-Key", key);
                if (pass == 0) {
                    var upload = request.uri(URI.create(base + "?name=Persistent")).header("X-TestPilot","local")
                            .header("Content-Type","application/octet-stream")
                            .POST(HttpRequest.BodyPublishers.ofByteArray(PlanningTests.sample())).build();
                    var response = client.send(upload, HttpResponse.BodyHandlers.ofString());
                    assertEquals(200, response.statusCode());
                    project = json.readTree(response.body()).get("id").asString();
                } else {
                    var data = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
                    assertEquals(200, data.statusCode());
                    assertEquals(project, json.readTree(data.body()).get(0).get("id").asString());
                }
            }
        }
    }

    @Test
    void reconnectsToDisposableWorkspace() throws Exception {
        assertEquals("disposable", System.getenv("TESTPILOT_DB_TEST"));
        var env = new StandardEnvironment();
        var first = new PostgresWorkspace(env);
        var project = first.create("Sample", new ContractParser().parse(PlanningTests.sample()));
        try {
            var plan = first.planned(project, 0, new Planner(null).plan(project.contract().operations().getFirst(), false));
            var run = new ExecutionService(first).execute(plan, ExecutionService.Target.LOCAL);
            var restarted = new PostgresWorkspace(env);
            assertEquals(plan, restarted.get(plan.id()));
            assertEquals(run, restarted.get(plan.id(), run.id()));
            assertEquals(run, restarted.list(plan.id()).getFirst());
            assertThrows(NoSuchElementException.class, () -> restarted.get(UUID.randomUUID(), run.id()));
        } finally {
            first.delete(project.id());
        }
        assertTrue(first.list(project.id()).isEmpty());
    }
}
