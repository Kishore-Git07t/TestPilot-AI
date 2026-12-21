package io.github.kishoregit07t.testpilot.project;

import io.github.kishoregit07t.testpilot.planning.Planner;
import io.github.kishoregit07t.testpilot.execution.OrderPlan;
import io.github.kishoregit07t.testpilot.spec.Contract;
import java.util.List;
import java.util.UUID;

/** UI hint only. ExecutionService independently checks each case before sending. */
public record ProjectView(UUID id, String name, Contract contract, int operation,
                          List<Planner.Scenario> scenarios, int fixtureOperation, List<OrderPlan.Step> orderSteps) {
    static ProjectView of(Projects.Project project, OrderPlan orders) {
        var operations = project.contract().operations();
        int fixture = -1;
        for (int i = 0; i < operations.size(); i++) {
            var op = operations.get(i);
            if (Planner.supports(op) && (op.responses().containsKey(200) || op.responses().containsKey(404))) {
                fixture = i;
                break;
            }
        }
        return new ProjectView(project.id(), project.name(), project.contract(),
                project.operation(), project.scenarios(), fixture, orders.matches(project) ? OrderPlan.STEPS : List.of());
    }
}
