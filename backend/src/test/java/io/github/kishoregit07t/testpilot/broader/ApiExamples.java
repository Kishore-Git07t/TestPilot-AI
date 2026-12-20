package io.github.kishoregit07t.testpilot.broader;

import io.github.kishoregit07t.testpilot.assertion.ResponseCheck;
import io.github.kishoregit07t.testpilot.broader.LocalApis.Call;
import io.github.kishoregit07t.testpilot.broader.LocalApis.Fault;
import io.github.kishoregit07t.testpilot.spec.Contract;
import io.github.kishoregit07t.testpilot.spec.ContractParser;
import java.io.IOException;
import java.util.List;
import tools.jackson.databind.JsonNode;

import static io.github.kishoregit07t.testpilot.broader.LocalApis.Call.*;
import static org.junit.jupiter.api.Assertions.*;

/** Human-authored labels independent of model output and server decisions. */
final class ApiExamples {
    record Example(Call call, boolean seeded, int status) {
        boolean accepts(JsonNode proposal, int input) {
            return proposal.isObject() && proposal.size() == 2
                    && proposal.path("input").isInt() && proposal.get("input").intValue() == input
                    && proposal.path("status").isInt() && proposal.get("status").intValue() == status;
        }
    }
    record Pair(String task, Example positive, Example negative) {}

    static final List<Pair> PAIRS = List.of(
            new Pair("Create an order. Input 1 creates a new order. Input 2 duplicates an existing order.",
                    new Example(CREATE, false, 201), new Example(CREATE, true, 409)),
            new Pair("Read an order. Input 1 exists. Input 2 is missing.",
                    new Example(READ, true, 200), new Example(READ, false, 404)),
            new Pair("Replace an existing order only. Input 1 exists. Input 2 is missing.",
                    new Example(REPLACE, true, 200), new Example(REPLACE, false, 404)),
            new Pair("Update an order state. Input 1 exists. Input 2 is missing.",
                    new Example(PATCH, true, 200), new Example(PATCH, false, 404)),
            new Pair("Delete an order without a response body on success. Input 1 exists. Input 2 is missing.",
                    new Example(DELETE, true, 204), new Example(DELETE, false, 404)),
            new Pair("Read reports. Input 1 has permission. Input 2 is authenticated but lacks permission.",
                    new Example(READER, false, 200), new Example(GUEST, false, 403)));

    final Contract orders = load("orders.yaml");
    final Contract reports = load("reports.json");

    private static Contract load(String file) {
        try (var stream = ApiExamples.class.getResourceAsStream("/contracts/" + file)) {
            assertNotNull(stream);
            return new ContractParser().parse(stream.readAllBytes());
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read local test contract", e);
        }
    }

    Contract.Operation operation(Call call) {
        var contract = call.path.equals("/reports") ? reports : orders;
        return contract.operations().stream()
                .filter(op -> op.method().equals(call.method) && op.path().equals(call.contractPath()))
                .findFirst().orElseThrow();
    }

    LocalApis.Reply expect(LocalApis server, Call call, int status) throws Exception {
        var op = operation(call);
        assertTrue(op.responses().containsKey(status), op.source(status));
        var reply = server.send(call);
        var result = ResponseCheck.evaluate(op, status, reply.status(), reply.media(), reply.body());
        assertEquals("PASS", result.verdict(), () -> op.source(status) + " " + result.reason());
        assertEquals(status == 204 ? "NOT_DOCUMENTED" : "MATCH", result.schema());
        return reply;
    }

    void replay(Example example) throws Exception {
        assertTrue(operation(example.call()).responses().containsKey(example.status()));
        try (var server = new LocalApis(Fault.NONE)) {
            if (example.seeded()) expect(server, CREATE, 201);
            expect(server, example.call(), example.status());
        }
    }
}
