package io.github.kishoregit07t.testpilot.project;

import io.github.kishoregit07t.testpilot.assertion.ResponseSamples;
import io.github.kishoregit07t.testpilot.execution.OrderPlan;
import io.github.kishoregit07t.testpilot.planning.Planner;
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
    private final ResponseSamples samples;
    private final OrderPlan orders;

    public ProjectApi(Projects projects, ContractParser parser, Planner planner, ResponseSamples samples, OrderPlan orders) {
        this.projects = projects;
        this.parser = parser;
        this.planner = planner;
        this.samples = samples;
        this.orders = orders;
    }

    @PostMapping(consumes = "application/octet-stream")
    public ProjectView upload(@RequestParam String name, HttpServletRequest request) throws IOException {
        var contract = parser.parse(request.getInputStream().readNBytes(ContractParser.MAX_BYTES + 1));
        return ProjectView.of(projects.create(name, contract), orders);
    }

    @GetMapping
    public List<ProjectView> list() {
        return projects.all().stream().map(project -> ProjectView.of(project, orders)).toList();
    }

    @PostMapping(path = "/{id}/sample", consumes = "application/octet-stream")
    public ResponseSamples.Result sample(@PathVariable UUID id, @RequestParam int operation,
                                         @RequestParam int expected, @RequestParam int actual,
                                         HttpServletRequest request) throws IOException {
        var project = projects.get(id);
        return samples.check(project, operation, expected, actual,
                request.getInputStream().readNBytes(ResponseSamples.MAX_BYTES + 1));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable UUID id) {
        projects.delete(id);
    }

    @PostMapping("/{id}/plan")
    public ProjectView plan(@PathVariable UUID id, @RequestParam int operation, @RequestParam boolean ai) {
        var project = projects.get(id);
        if (orders.matches(project)) throw new IllegalArgumentException();
        var operations = project.contract().operations();
        if (operation < 0 || operation >= operations.size()) throw new IllegalArgumentException();
        return ProjectView.of(projects.planned(project, operation, planner.plan(operations.get(operation), ai)), orders);
    }
}
