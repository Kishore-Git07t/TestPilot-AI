package io.github.kishoregit07t.testpilot.execution;

import io.github.kishoregit07t.testpilot.project.Projects.Project;
import java.time.Duration;
import java.util.UUID;
import java.util.function.LongSupplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.SessionScope;

@Component
@SessionScope
public class OrderReviews {
    private final OrderPlan plan;
    private final ExecutionService engine;
    private final LongSupplier now;
    private UUID projectId;
    private UUID ticket;
    private long issued;

    @Autowired
    public OrderReviews(OrderPlan plan, ExecutionService engine) {
        this(plan, engine, System::nanoTime);
    }

    OrderReviews(OrderPlan plan, ExecutionService engine, LongSupplier now) {
        this.plan = plan;
        this.engine = engine;
        this.now = now;
    }

    public synchronized UUID review(Project project) {
        if (!plan.matches(project)) throw new IllegalArgumentException();
        projectId = project.id();
        issued = now.getAsLong();
        ticket = UUID.randomUUID();
        return ticket;
    }

    private synchronized void consume(Project project, String decision) {
        if (ticket == null || !project.id().equals(projectId) || !plan.matches(project)
                || !decision.equals("approve:" + ticket) || now.getAsLong() - issued >= Duration.ofMinutes(2).toNanos()) {
            throw new IllegalArgumentException();
        }
        ticket = null;
    }

    public synchronized void cancel(Project project, String decision) {
        if (ticket != null && project.id().equals(projectId) && decision.equals("cancel:" + ticket)) ticket = null;
    }

    public Run confirm(Project project, String decision) {
        consume(project, decision);
        return engine.executeOrders(project, plan);
    }
}
