package io.github.kishoregit07t.testpilot.project;

import io.github.kishoregit07t.testpilot.planning.Planner.Scenario;
import io.github.kishoregit07t.testpilot.execution.OrderPlan;
import io.github.kishoregit07t.testpilot.spec.Contract;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.SessionScope;

@Component
@SessionScope
public class Projects {
    public record Project(UUID id, String name, Contract contract, int operation, List<Scenario> scenarios) {}
    private final Map<UUID, Project> entries = new LinkedHashMap<>();

    public synchronized Project create(String name, Contract contract) {
        return insert(newProject(name, contract));
    }

    public synchronized Project createOrders(OrderPlan plan) {
        return insert(new Project(UUID.randomUUID(), "Orders demo", plan.contract(), 0, plan.scenarios()));
    }

    protected Project insert(Project project) {
        if (entries.size() >= 12) throw new IllegalArgumentException();
        entries.put(project.id(), project);
        return project;
    }

    protected Project newProject(String name, Contract contract) {
        if (!name.matches("[\\p{L}0-9 ._-]{1,60}") || name.isBlank())
            throw new IllegalArgumentException();
        return new Project(UUID.randomUUID(), name.strip(), contract, -1, List.of());
    }

    public synchronized void delete(UUID id) {
        if (entries.remove(id) == null) throw new NoSuchElementException();
    }

    public synchronized Project get(UUID id) {
        var project = entries.get(id);
        if (project == null) throw new NoSuchElementException();
        return project;
    }

    public synchronized List<Project> all() {
        return List.copyOf(entries.values());
    }

    public synchronized Project planned(Project original, int operation, List<Scenario> scenarios) {
        var updated = new Project(original.id(), original.name(), original.contract(), operation, List.copyOf(scenarios));
        if (!entries.replace(original.id(), original, updated)) throw new IllegalStateException();
        return updated;
    }
}
