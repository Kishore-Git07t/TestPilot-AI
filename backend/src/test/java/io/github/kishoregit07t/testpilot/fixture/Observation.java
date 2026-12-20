package io.github.kishoregit07t.testpilot.fixture;

import java.net.http.HttpHeaders;
import java.time.Duration;

/** Evidence for one case. Only a complete response has an HTTP status to compare. */
public record Observation(ItemTestCase testCase, Duration elapsed, Outcome outcome) {
    public sealed interface Outcome permits Response, Problem {}

    public record Response(int status, HttpHeaders headers, String body) implements Outcome {}

    public enum Problem implements Outcome {
        BLOCKED, TIMEOUT, IO_ERROR
    }
}
