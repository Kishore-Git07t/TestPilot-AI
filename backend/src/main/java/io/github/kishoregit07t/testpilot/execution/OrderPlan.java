package io.github.kishoregit07t.testpilot.execution;

import com.fasterxml.jackson.annotation.JsonIgnore;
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

    public record Step(String title, String method, String path, String body, int expected,
                       @JsonIgnore String expectedOrder) {
        Step(String title, String method, String path, String body, int expected) {
            this(title, method, path, body, expected, null);
        }
    }
    private static final String ITEM = "/orders/1";
    private static final Step MISSING_LINES = new Step("Reject missing lines", "POST", "/orders",
            """
            {"id":1,"state":"new"}""", 400);
    public static final List<Step> STEPS = List.of(
            MISSING_LINES,
            new Step("Create order", "POST", "/orders", INITIAL, 201, INITIAL),
            new Step("Reject duplicate ID", "POST", "/orders", REPLACEMENT, 409),
            new Step("Verify original lines", "GET", ITEM, "", 200, INITIAL),
            new Step("Replace order lines", "PUT", ITEM, REPLACEMENT, 200, REPLACEMENT),
            new Step("Verify replacement", "GET", ITEM, "", 200, REPLACEMENT),
            new Step("Mark as shipped", "PATCH", ITEM, PATCH, 200, SHIPPED),
            new Step("Verify shipment", "GET", ITEM, "", 200, SHIPPED),
            new Step("Delete order", "DELETE", ITEM, "", 204),
            new Step("Reject replacement after deletion", "PUT", ITEM, REPLACEMENT, 404),
            new Step("Reject patch after deletion", "PATCH", ITEM, PATCH, 404),
            new Step("Reject repeated deletion", "DELETE", ITEM, "", 404),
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
            // Only this fixed missing-lines example must violate the request schema.
            var required = step == MISSING_LINES ? SchemaCheck.Result.MISMATCH : SchemaCheck.Result.MATCH;
            if (op.secured() || !op.responses().containsKey(step.expected())
                    || (step.body().isEmpty() ? !op.requestSchema().isNull()
                    : SchemaCheck.check(op.requestSchema(), json.readTree(step.body())) != required)) {
                throw new IllegalStateException("Orders plan does not match the bundled contract");
            }
            return new Scenario(step.method() + " " + step.path(), 1, step.expected(),
                    op.source(step.expected()), "orders-v2", "");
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
