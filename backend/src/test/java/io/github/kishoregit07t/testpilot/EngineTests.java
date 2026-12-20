package io.github.kishoregit07t.testpilot;

import io.github.kishoregit07t.testpilot.execution.*;
import io.github.kishoregit07t.testpilot.execution.ExecutionService.Target;
import io.github.kishoregit07t.testpilot.planning.Planner;
import io.github.kishoregit07t.testpilot.project.Projects;
import io.github.kishoregit07t.testpilot.spec.ContractParser;
import java.io.IOException;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EngineTests {
    static Projects.Project sample(String contract) {
        var store = new Projects();
        var project = store.create("Items", new ContractParser().parse(contract.getBytes()));
        return store.planned(project, 0, new Planner(null).plan(project.contract().operations().getFirst(), false));
    }

    @Test
    void storesBothChecksAndIsolatesRuns() throws IOException {
        var store = new SessionRuns();
        var engine = new ExecutionService(store);
        var project = sample(new String(PlanningTests.sample()));
        var run = engine.execute(project, Target.LOCAL);
        assertTrue(run.findings().stream().allMatch(f -> f.verdict().equals("PASS") && f.schema().equals("MATCH")));
        assertEquals(run, store.get(project.id(), run.id()));
        assertThrows(NoSuchElementException.class, () -> store.get(UUID.randomUUID(), run.id()));
        var bad = engine.execute(project, Target.LOCAL_DEFECT);
        assertEquals("FAIL", bad.findings().getLast().verdict());
        assertEquals(200, bad.findings().getLast().actual());
        assertEquals(List.of(bad, run), store.list(project.id()));
    }

    @Test
    void rechecksPolicyAndFailsClosedOnUnknownRules() throws IOException {
        String yaml = new String(PlanningTests.sample());
        var engine = new ExecutionService(new SessionRuns());
        for (var denied : List.of(yaml.replace("get:", "post:"), yaml.replace("/items", "/users"),
                yaml + "\nsecurity: [{key: []}]")) {
            var run = engine.execute(sample(denied), Target.LOCAL);
            assertTrue(run.findings().stream().allMatch(f -> f.verdict().equals("BLOCKED") && f.actual() == null));
        }
        var wrong = engine.execute(sample(yaml.replace("id, name", "id, price")), Target.LOCAL);
        assertEquals("FAIL", wrong.findings().getFirst().verdict());
        var unknown = engine.execute(sample(yaml.replace("type: string", "type: string\n                    minLength: 2")), Target.LOCAL);
        assertEquals("UNVERIFIED", unknown.findings().getFirst().verdict());
    }

    @Test
    void oneRunAtATime() throws Exception {
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var project = sample(new String(PlanningTests.sample()));
        var engine = new ExecutionService(new SessionRuns() {
            @Override public void save(Run run) {
                entered.countDown();
                try {
                    release.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        });
        try (var tasks = Executors.newVirtualThreadPerTaskExecutor()) {
            var active = tasks.submit(() -> engine.execute(project, Target.LOCAL));
            try {
                assertTrue(entered.await(5, TimeUnit.SECONDS));
                assertThrows(IllegalStateException.class, () -> engine.execute(project, Target.LOCAL));
            } finally {
                release.countDown();
            }
            assertEquals(2, active.get().findings().size());
        }
    }
}
