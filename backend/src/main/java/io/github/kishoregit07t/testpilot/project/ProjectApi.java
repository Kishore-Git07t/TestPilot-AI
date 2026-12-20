package io.github.kishoregit07t.testpilot.project;

import io.github.kishoregit07t.testpilot.planning.Planner;
import io.github.kishoregit07t.testpilot.project.Projects.Project;
import io.github.kishoregit07t.testpilot.spec.ContractParser;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/projects")
public class ProjectApi {
    private final Projects projects;
    private final ContractParser parser;
    private final Planner planner;

    public ProjectApi(Projects projects, ContractParser parser, Planner planner) {
        this.projects = projects;
        this.parser = parser;
        this.planner = planner;
    }

    @PostMapping(consumes = "application/octet-stream")
    public Project upload(@RequestParam String name, HttpServletRequest request) throws IOException {
        return projects.create(name, parser.parse(request.getInputStream().readNBytes(ContractParser.MAX_BYTES + 1)));
    }

    @GetMapping
    public List<Project> list() {
        return projects.all();
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable UUID id) {
        projects.delete(id);
    }

    @PostMapping("/{id}/plan")
    public Project plan(@PathVariable UUID id, @RequestParam int operation, @RequestParam boolean ai) {
        var project = projects.get(id);
        var operations = project.contract().operations();
        if (operation < 0 || operation >= operations.size()) throw new IllegalArgumentException();
        return projects.planned(project, operation, planner.plan(operations.get(operation), ai));
    }
}
