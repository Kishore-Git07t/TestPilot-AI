package io.github.kishoregit07t.testpilot.execution;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Semaphore;

import io.github.kishoregit07t.testpilot.assertion.ResponseCheck;
import io.github.kishoregit07t.testpilot.assertion.StatusCheck;
import io.github.kishoregit07t.testpilot.execution.Run.Finding;
import io.github.kishoregit07t.testpilot.fixture.FixtureRunner;
import io.github.kishoregit07t.testpilot.fixture.ItemTestCase;
import io.github.kishoregit07t.testpilot.fixture.Observation;
import io.github.kishoregit07t.testpilot.planning.Planner;
import io.github.kishoregit07t.testpilot.planning.Planner.Scenario;
import io.github.kishoregit07t.testpilot.project.Projects.Project;
import io.github.kishoregit07t.testpilot.spec.Contract.Operation;
import org.springframework.stereotype.Service;

@Service
public class ExecutionService {
    public enum Target { LOCAL, LOCAL_DEFECT }
    private final RunRepository runs;
    private final Semaphore slot = new Semaphore(1);

    public ExecutionService(RunRepository runs) {
        this.runs = runs;
    }

    Run executeOrders(Project project, OrderPlan plan) {
        if (!plan.matches(project)) throw new IllegalArgumentException();
        if (!slot.tryAcquire()) throw new IllegalStateException();
        try {
            var run = new Run(UUID.randomUUID(), project.id(), Instant.now(), OrderPlan.TARGET,
                    project.operation(), OrderRunner.execute(plan));
            runs.save(run);
            return run;
        } catch (IOException failed) {
            throw new IllegalStateException();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException();
        } finally {
            slot.release();
        }
    }

    public Run execute(Project project, Target target) {
        if (project.scenarios().size() != 2 || target == null) throw new IllegalArgumentException();
        if (!slot.tryAcquire()) throw new IllegalStateException();
        var started = Instant.now();
        var findings = new ArrayList<Finding>();
        try (var runner = new FixtureRunner(target == Target.LOCAL_DEFECT)) {
            var op = project.contract().operations().get(project.operation());
            for (var scenario : project.scenarios()) findings.add(observe(op, scenario, runner));
            var run = new Run(UUID.randomUUID(), project.id(), started, target.name(), project.operation(), List.copyOf(findings));
            runs.save(run);
            return run;
        } catch (IOException ex) {
            throw new IllegalStateException();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException();
        } finally {
            slot.release();
        }
    }

    private Finding observe(Operation op, Scenario scenario, FixtureRunner runner) throws InterruptedException {
        var approved = ItemTestCase.CASES.stream().filter(c -> c.itemId() == scenario.input()
                && c.expectedStatus() == scenario.expected()).findFirst();
        if (!Planner.supports(op) || !scenario.review().isEmpty() || approved.isEmpty()
                || !op.responses().containsKey(scenario.expected())
                || !op.source(scenario.expected()).equals(scenario.source())) {
            return new Finding(scenario, null, "", "", 0, "NOT_RUN", "BLOCKED", "Outside fixture policy");
        }
        var observation = runner.execute(approved.get());
        var check = new StatusCheck(observation);
        long micros = observation.elapsed().toNanos() / 1000;
        if (!(observation.outcome() instanceof Observation.Response response)) {
            return new Finding(scenario, null, "", "", micros, "NOT_RUN", check.verdict().name(),
                    observation.outcome().toString());
        }
        var contentType = response.headers().firstValue("Content-Type").orElse("");
        var result = ResponseCheck.evaluate(op, scenario.expected(), response.status(), contentType, response.body());
        // Only the built-in fixture's synthetic JSON and content type are retained.
        String evidence = result.schema().equals("MISMATCH") ? "" : response.body();
        return new Finding(scenario, response.status(), contentType, evidence, micros,
                result.schema(), result.verdict(), result.reason());
    }
}
