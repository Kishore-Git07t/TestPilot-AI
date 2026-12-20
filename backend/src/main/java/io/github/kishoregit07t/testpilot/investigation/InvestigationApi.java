package io.github.kishoregit07t.testpilot.investigation;

import io.github.kishoregit07t.testpilot.execution.RunRepository;
import io.github.kishoregit07t.testpilot.project.Projects;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
public class InvestigationApi {
    private final Projects projects;
    private final RunRepository runs;
    private final Investigator investigator;

    public InvestigationApi(Projects projects, RunRepository runs, Investigator investigator) {
        this.projects = projects;
        this.runs = runs;
        this.investigator = investigator;
    }

    @PostMapping("/api/projects/{project}/runs/{run}/investigate")
    public Investigator.Report investigate(@PathVariable UUID project, @PathVariable UUID run,
                                           @RequestParam int index) {
        return investigator.investigate(runs.get(projects.get(project).id(), run), index);
    }
}
