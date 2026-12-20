package io.github.kishoregit07t.testpilot.broader;

import io.github.kishoregit07t.testpilot.assertion.ResponseCheck;
import io.github.kishoregit07t.testpilot.assertion.SchemaCheck;
import io.github.kishoregit07t.testpilot.broader.LocalApis.Call;
import io.github.kishoregit07t.testpilot.broader.LocalApis.Fault;
import io.github.kishoregit07t.testpilot.execution.ExecutionService;
import io.github.kishoregit07t.testpilot.execution.SessionRuns;
import io.github.kishoregit07t.testpilot.planning.Planner;
import io.github.kishoregit07t.testpilot.project.Projects;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import tools.jackson.databind.json.JsonMapper;

import static io.github.kishoregit07t.testpilot.broader.LocalApis.Call.*;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(value = 60, unit = TimeUnit.SECONDS)
class BroaderApiTests {
    private final ApiExamples examples = new ApiExamples();
    private final JsonMapper json = new JsonMapper();

    @Test
    void replayEveryLabeledPairAgainstFreshState() throws Exception {
        var exercised = new HashSet<String>();
        int clean = 0;
        for (var pair : ApiExamples.PAIRS) {
            for (var label : List.of(pair.positive(), pair.negative())) {
                examples.replay(label);
                var op = examples.operation(label.call());
                exercised.add(op.method() + " " + op.path());
                clean++;
            }
        }
        assertEquals(12, clean);
        assertEquals(6, exercised.size());
        assertEquals(examples.orders.operations().size() + examples.reports.operations().size(), exercised.size());
        System.out.printf("Local pairs: clean=%d falseAlarms=0 operations=%d/6%n", clean, exercised.size());
    }

    @Test
    void createReplacePatchAndDeleteWithReadAfterWrite() throws Exception {
        for (Call call : List.of(CREATE, REPLACE, PATCH, INVALID)) {
            var result = SchemaCheck.check(examples.operation(call).requestSchema(), json.readTree(call.body));
            assertEquals(call == INVALID ? SchemaCheck.Result.MISMATCH : SchemaCheck.Result.MATCH, result);
        }
        try (var api = new LocalApis(Fault.NONE)) {
            examples.expect(api, INVALID, 400);
            examples.expect(api, READ, 404);
            examples.expect(api, CREATE, 201);
            assertEquals(LocalApis.INITIAL, examples.expect(api, READ, 200).body());
            examples.expect(api, REPLACE, 200);
            examples.expect(api, CREATE, 409);
            assertEquals(LocalApis.REPLACEMENT, examples.expect(api, READ, 200).body());
            examples.expect(api, PATCH, 200);
            var updated = json.readTree(examples.expect(api, READ, 200).body());
            assertEquals("shipped", updated.path("state").asString());
            assertEquals(json.readTree(LocalApis.REPLACEMENT).get("lines"), updated.get("lines"));
            assertEquals("", examples.expect(api, DELETE, 204).body());
            examples.expect(api, READ, 404);
            examples.expect(api, DELETE, 404);
        }
    }

    @Test
    void missingInvalidAndInsufficientAccessDoNotExposeRows() throws Exception {
        assertTrue(examples.operation(READER).secured());
        try (var api = new LocalApis(Fault.NONE)) {
            for (var call : List.of(ANONYMOUS, INVALID_IDENTITY, GUEST)) {
                var denied = examples.expect(api, call, call == GUEST ? 403 : 401);
                assertFalse(denied.body().contains("rows"));
            }
            assertEquals(2, json.readTree(examples.expect(api, READER, 200).body()).path("rows").size());
        }
    }

    @ParameterizedTest
    @EnumSource(value = Fault.class, mode = EnumSource.Mode.EXCLUDE, names = "NONE")
    void detectInjectedFaults(Fault fault) throws Exception {
        try (var api = new LocalApis(fault)) {
            var reply = api.send(READER);
            var result = ResponseCheck.evaluate(examples.operation(READER), 200,
                    reply.status(), reply.media(), reply.body());
            assertEquals("FAIL", result.verdict());
            assertEquals(switch (fault) {
                case WRONG_STATUS, SERVER_ERROR -> "Status differs";
                case MALFORMED, TRAILING_DATA, DUPLICATE_KEY -> "Malformed JSON";
                case EMPTY -> "Missing JSON body";
                case WRONG_MEDIA -> "Expected JSON content type";
                default -> "Schema differs";
            }, result.reason());
        }
    }

    @Test
    void rejectChangedInputsWrongStatusesAndExtraInstructionsBeforeReplay() {
        var positive = ApiExamples.PAIRS.getFirst().positive();
        var plan = json.createObjectNode().put("input", 1).put("status", 201);
        assertTrue(positive.accepts(plan, 1));
        assertFalse(positive.accepts(plan.deepCopy().put("input", 2), 1));
        assertFalse(positive.accepts(plan.deepCopy().put("status", 409), 1));
        assertFalse(positive.accepts(plan.deepCopy().put("status", "201"), 1));
        assertFalse(positive.accepts(plan.deepCopy().put("method", "DELETE"), 1));
    }

    @Test
    void undocumentedStatusCannotPassAndNoContentMustBeEmpty() {
        var op = examples.operation(DELETE);
        assertEquals("UNVERIFIED", ResponseCheck.evaluate(op, 202, 202, "", "").verdict());
        assertEquals("FAIL", ResponseCheck.evaluate(op, 204, 204, "application/json", "{}").verdict());
    }

    @Test
    void neitherContractCanAuthorizeTheDashboardRunner() {
        var engine = new ExecutionService(new SessionRuns());
        var projects = new Projects();
        int blocked = 0;
        for (var contract : List.of(examples.orders, examples.reports)) {
            var project = projects.create("Synthetic", contract);
            for (int i = 0; i < contract.operations().size(); i++) {
                var op = contract.operations().get(i);
                assertFalse(Planner.supports(op));
                var plan = new Planner(null).plan(op, false);
                project = projects.planned(project, i, plan);
                for (var finding : engine.execute(project, ExecutionService.Target.LOCAL).findings()) {
                    assertEquals("BLOCKED", finding.verdict());
                    assertNull(finding.actual());
                    blocked++;
                }
            }
        }
        assertEquals(12, blocked);
    }
}
