package io.github.kishoregit07t.testpilot.project;

import io.github.kishoregit07t.testpilot.execution.OrderPlan;
import io.github.kishoregit07t.testpilot.execution.OrderReviews;
import io.github.kishoregit07t.testpilot.execution.Run;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value = "/api/projects", consumes = "application/octet-stream")
public class OrderApi {
    public record Review(UUID ticket) {}

    private final Projects projects;
    private final OrderPlan plan;
    private final OrderReviews reviews;

    public OrderApi(Projects projects, OrderPlan plan, OrderReviews reviews) {
        this.projects = projects;
        this.plan = plan;
        this.reviews = reviews;
    }

    @PostMapping("/orders-demo")
    public ProjectView create(HttpServletRequest request) throws IOException {
        requireEmpty(request);
        return ProjectView.of(projects.createOrders(plan), plan);
    }

    @PostMapping("/{id}/orders/review")
    public Review review(@PathVariable UUID id, HttpServletRequest request) throws IOException {
        requireEmpty(request);
        return new Review(reviews.review(projects.get(id)));
    }

    @PostMapping("/{id}/orders/confirm")
    public Run confirm(@PathVariable UUID id, HttpServletRequest request) throws IOException {
        return reviews.confirm(projects.get(id), decision(request));
    }

    @PostMapping("/{id}/orders/cancel")
    public void cancel(@PathVariable UUID id, HttpServletRequest request) throws IOException {
        reviews.cancel(projects.get(id), decision(request));
    }

    private static void requireEmpty(HttpServletRequest request) throws IOException {
        if (request.getQueryString() != null || request.getInputStream().read() != -1) throw new IllegalArgumentException();
    }

    private static String decision(HttpServletRequest request) throws IOException {
        if (request.getQueryString() != null) throw new IllegalArgumentException();
        return new String(request.getInputStream().readNBytes(45), StandardCharsets.US_ASCII);
    }
}
