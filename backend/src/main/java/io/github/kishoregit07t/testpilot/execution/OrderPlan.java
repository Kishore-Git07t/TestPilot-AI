package io.github.kishoregit07t.testpilot.execution;

import io.github.kishoregit07t.testpilot.assertion.SchemaCheck;
import io.github.kishoregit07t.testpilot.planning.Planner.Scenario;
import io.github.kishoregit07t.testpilot.project.Projects.Project;
import io.github.kishoregit07t.testpilot.spec.Contract;
import io.github.kishoregit07t.testpilot.spec.ContractParser;
import java.io.IOException;
import java.util.List;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** The catalog checks expectations. Only this code defines requests and their order. */
@Component
public final class OrderPlan {
    public static final String TARGET = "LOCAL_ORDERS";
    static final String INITIAL = """
            {"id":1,"state":"new","lines":[{"sku":"A","quantity":1}]}""";
    static final String REPLACEMENT = """
            {"id":1,"state":"new","lines":[{"sku":"B","quantity":2},{"sku":"C","quantity":3}]}""";
    static final String PATCH = """
            {"state":"shipped"}""";
    static final String SHIPPED = REPLACEMENT.replace("\"new\"", "\"shipped\"");

    public record Step(String title, String method, String path, String body, int expected) {}
    private static final String ITEM = "/orders/1";
    public static final List<Step> STEPS = List.of(
            new Step("Create order", "POST", "/orders", INITIAL, 201),
            new Step("Read new order", "GET", ITEM, "", 200),
            new Step("Replace order lines", "PUT", ITEM, REPLACEMENT, 200),
            new Step("Verify replacement", "GET", ITEM, "", 200),
            new Step("Mark as shipped", "PATCH", ITEM, PATCH, 200),
            new Step("Verify shipment", "GET", ITEM, "", 200),
            new Step("Delete order", "DELETE", ITEM, "", 204),
            new Step("Confirm removal", "GET", ITEM, "", 404));

    private final Contract contract;
    private final List<Scenario> scenarios;

    public OrderPlan(ContractParser parser) throws IOException {
        try (var stream = OrderPlan.class.getResourceAsStream("/contracts/orders.yaml")) {
            if (stream == null) throw new IOException("Missing Orders contract");
            contract = parser.parse(stream.readAllBytes());
        }
        var json = new JsonMapper();
        scenarios = STEPS.stream().map(step -> {
            var op = operation(step);
            if (op.secured() || !op.responses().containsKey(step.expected())
                    || (step.body().isEmpty() ? !op.requestSchema().isNull()
                    : SchemaCheck.check(op.requestSchema(), json.readTree(step.body())) != SchemaCheck.Result.MATCH)) {
                throw new IllegalStateException("Orders plan does not match the bundled contract");
            }
            return new Scenario(step.method() + " " + step.path(), 1, step.expected(),
                    op.source(step.expected()), "orders-v1", "");
        }).toList();
    }

    public Contract contract() { return contract; }
    public List<Scenario> scenarios() { return scenarios; }

    Contract.Operation operation(Step step) {
        String path = step.path().equals(ITEM) ? "/orders/{id}" : "/orders";
        return contract.operations().stream().filter(op -> op.path().equals(path)
                && op.method().equals(step.method())).findFirst().orElseThrow();
    }

    public boolean matches(Project project) {
        return project.operation() == 0 && project.scenarios().equals(scenarios) && project.contract().equals(contract);
    }
}
