package io.github.kishoregit07t.testpilot.assertion;

import java.util.OptionalInt;

import io.github.kishoregit07t.testpilot.fixture.Observation;
import io.github.kishoregit07t.testpilot.fixture.Observation.Problem;
import io.github.kishoregit07t.testpilot.fixture.Observation.Response;

/** Derives a verdict from an observation without sending requests or modifying the evidence. */
public record StatusCheck(Observation observation) {
    public enum Verdict {
        PASS, FAIL, BLOCKED, EXECUTION_ERROR
    }

    public int expectedStatus() {
        return observation.testCase().expectedStatus();
    }

    public OptionalInt actualStatus() {
        return observation.outcome() instanceof Response response
                ? OptionalInt.of(response.status()) : OptionalInt.empty();
    }

    public Verdict verdict() {
        return switch (observation.outcome()) {
            case Response response -> response.status() == expectedStatus() ? Verdict.PASS : Verdict.FAIL;
            case Problem.BLOCKED -> Verdict.BLOCKED;
            case Problem.TIMEOUT, Problem.IO_ERROR -> Verdict.EXECUTION_ERROR;
        };
    }
}
