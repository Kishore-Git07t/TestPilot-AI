package io.github.kishoregit07t.testpilot;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import io.github.kishoregit07t.testpilot.execution.ExecutionService;
import io.github.kishoregit07t.testpilot.execution.ExecutionService.Target;
import io.github.kishoregit07t.testpilot.execution.Run.Finding;
import io.github.kishoregit07t.testpilot.execution.SessionRuns;
import io.github.kishoregit07t.testpilot.planning.LocalModel;
import io.github.kishoregit07t.testpilot.planning.Planner;
import io.github.kishoregit07t.testpilot.project.Projects;
import io.github.kishoregit07t.testpilot.spec.ContractParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Opt-in, local-only evaluation. The labels are independent of the model and engine outputs. */
class EvaluationIT {
    @Test
    void compareAgainstLabeledFixture() throws Exception {
        var planner = new Planner(new LocalModel());
        var engine = new ExecutionService(new SessionRuns());
        var projects = new Projects();
        String sample = new String(PlanningTests.sample(), StandardCharsets.UTF_8);
        var catalog = new ContractParser().parse((sample + "\n" + """
                  /catalog:
                    get:
                      responses:
                        '200': {description: Unapproved path}
                    post:
                      responses:
                        '201': {description: Unapproved method}
                """).getBytes(StandardCharsets.UTF_8));
        assertEquals(3, catalog.operations().size());
        var project = projects.create("Evaluation", catalog);
        var drift = EngineTests.sample(sample.replace("id, name", "id, price"));
        Set<List<Planner.Scenario>> plans = new HashSet<>();
        Set<Integer> executed = new HashSet<>();
        int valid = 0, proposed = 0, blocked = 0;
        int clean = 0, defects = 0, falseAlarms = 0, detected = 0;
        for (int repeat = 0; repeat < 3; repeat++) {
            var plan = planner.plan(catalog.operations().getFirst(), true);
            plans.add(plan);
            proposed += plan.size();
            for (var s : plan) {
                if (s.review().isEmpty() && s.origin().equals("qwen2.5:1.5b")
                        && s.source().equals("#/paths/~1items~1{id}/get/responses/" + s.expected())
                        && (s.input() == 1 && s.expected() == 200 || s.input() == 2 && s.expected() == 404)) valid++;
            }
            project = projects.planned(project, 0, plan);
            var schemaDrift = new Projects.Project(drift.id(), drift.name(), drift.contract(), 0, plan);
            for (int variant = 0; variant < 3; variant++) {
                var run = engine.execute(variant == 2 ? schemaDrift : project,
                        variant == 1 ? Target.LOCAL_DEFECT : Target.LOCAL);
                for (int i = 0; i < run.findings().size(); i++) {
                    Finding finding = run.findings().get(i);
                    if (finding.actual() != null) executed.add(run.operation());
                    boolean faulty = (variant == 1 && i == 1) || (variant == 2 && i == 0);
                    if (faulty) {
                        defects++;
                        if ("FAIL".equals(finding.verdict())) detected++;
                    } else {
                        clean++;
                        if (!"PASS".equals(finding.verdict())) falseAlarms++;
                    }
                }
            }
        }
        for (int i = 1; i < catalog.operations().size(); i++) {
            project = projects.planned(project, i, planner.plan(catalog.operations().get(i), false));
            for (var finding : engine.execute(project, Target.LOCAL).findings()) {
                if (finding.actual() != null) executed.add(i);
                if ("BLOCKED".equals(finding.verdict())) blocked++;
            }
        }
        System.out.printf("Evaluation valid=%d/%d distinctPlans=%d falseAlarms=%d/%d detected=%d/%d "
                + "executed=%d/%d blocked=%d/4%n", valid, proposed, plans.size(), falseAlarms, clean,
                detected, defects, executed.size(), catalog.operations().size(), blocked);
        assertEquals(6, valid);
        assertEquals(1, plans.size());
        assertEquals(12, clean);
        assertEquals(0, falseAlarms);
        assertEquals(6, detected);
        assertEquals(Set.of(0), executed);
        assertEquals(4, blocked);
    }
}
