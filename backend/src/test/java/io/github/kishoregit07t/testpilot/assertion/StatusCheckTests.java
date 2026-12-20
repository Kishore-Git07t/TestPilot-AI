package io.github.kishoregit07t.testpilot.assertion;

import java.net.http.HttpHeaders;
import java.time.Duration;
import java.util.Map;

import io.github.kishoregit07t.testpilot.assertion.StatusCheck.Verdict;
import io.github.kishoregit07t.testpilot.fixture.ItemTestCase;
import io.github.kishoregit07t.testpilot.fixture.Observation;
import io.github.kishoregit07t.testpilot.fixture.Observation.Problem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StatusCheckTests {
    private static final ItemTestCase MISSING = ItemTestCase.CASES.getLast();

    @Test
    void unexpectedSuccessFailsWithBothStatusesPreserved() {
        var headers = HttpHeaders.of(Map.of(), (name, value) -> true);
        var unexpected = new Observation.Response(200, headers, "{}");
        var check = new StatusCheck(new Observation(MISSING, Duration.ZERO, unexpected));

        assertEquals(Verdict.FAIL, check.verdict());
        assertEquals(404, check.expectedStatus());
        assertEquals(200, check.actualStatus().orElseThrow());
    }

    @ParameterizedTest
    @EnumSource(value = Problem.class, names = {"TIMEOUT", "IO_ERROR"})
    void incompleteResponsesRemainExecutionErrors(Problem problem) {
        var check = new StatusCheck(new Observation(MISSING, Duration.ofSeconds(5), problem));

        assertEquals(Verdict.EXECUTION_ERROR, check.verdict());
        assertEquals(problem, check.observation().outcome());
        assertTrue(check.actualStatus().isEmpty());
    }

    @Test
    void aBlockedRequestHasNoHttpStatus() {
        var check = new StatusCheck(new Observation(MISSING, Duration.ZERO, Problem.BLOCKED));

        assertEquals(Verdict.BLOCKED, check.verdict());
        assertTrue(check.actualStatus().isEmpty());
    }
}
