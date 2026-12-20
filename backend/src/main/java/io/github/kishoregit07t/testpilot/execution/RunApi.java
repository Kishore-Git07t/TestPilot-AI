package io.github.kishoregit07t.testpilot.execution;

import java.util.List;
import java.util.UUID;
import io.github.kishoregit07t.testpilot.project.Projects;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/projects/{project}/runs")
public class RunApi {
    private final Projects projects;
    private final ExecutionService engine;
    private final RunRepository runs;

    public RunApi(Projects projects, ExecutionService engine, RunRepository runs) {
        this.projects = projects;
        this.engine = engine;
        this.runs = runs;
    }

    @PostMapping
    public Run run(@PathVariable UUID project, @RequestParam ExecutionService.Target target) {
        return engine.execute(projects.get(project), target);
    }

    @GetMapping
    public List<Run> history(@PathVariable UUID project) {
        return runs.list(projects.get(project).id());
    }

    @GetMapping("/{id}")
    public Run get(@PathVariable UUID project, @PathVariable UUID id) {
        return runs.get(projects.get(project).id(), id);
    }
}
