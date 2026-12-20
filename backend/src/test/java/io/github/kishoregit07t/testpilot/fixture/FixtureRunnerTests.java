package io.github.kishoregit07t.testpilot.fixture;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

@Timeout(10)
class FixtureRunnerTests {
    private static final ItemTestCase FOUND = ItemTestCase.CASES.getFirst();

    @Test
    void blocksAnUnapprovedPathAndDuplicateSends() throws IOException, InterruptedException {
        var requests = new AtomicInteger();
        var server = new ItemsFixture(exchange -> {
            try (exchange) {
                requests.incrementAndGet();
                exchange.sendResponseHeaders(200, -1);
            }
        });
        try (var runner = new FixtureRunner(server, Duration.ofSeconds(3))) {
            var altered = new ItemTestCase(FOUND.caseId(), "GET", 3, 200, FOUND.contractReference());
            assertEquals(Observation.Problem.BLOCKED, runner.execute(altered).outcome());
            assertEquals(0, requests.get());

            assertInstanceOf(Observation.Response.class, runner.execute(FOUND).outcome());
            assertEquals(Observation.Problem.BLOCKED, runner.execute(FOUND).outcome());
            assertEquals(1, requests.get());
        }
    }

    @Test
    void recordsRedirectWithoutFollowingIt() throws IOException, InterruptedException {
        var requests = new AtomicInteger();
        var server = new ItemsFixture(exchange -> {
            try (exchange) {
                requests.incrementAndGet();
                exchange.getResponseHeaders().add("Location", "/items/2");
                exchange.sendResponseHeaders(302, -1);
            }
        });
        try (var runner = new FixtureRunner(server, Duration.ofSeconds(3))) {
            var response = assertInstanceOf(Observation.Response.class, runner.execute(FOUND).outcome());
            assertEquals(302, response.status());
            assertEquals(1, requests.get());
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {FixtureRunner.MAX_BODY_BYTES, FixtureRunner.MAX_BODY_BYTES + 1})
    void limitsChunkedBodiesDuringTransfer(int size) throws IOException, InterruptedException {
        var server = new ItemsFixture(exchange -> {
            try (exchange) {
                exchange.sendResponseHeaders(200, 0);
                exchange.getResponseBody().write(new byte[size]);
            }
        });
        try (var runner = new FixtureRunner(server, Duration.ofSeconds(3))) {
            var outcome = runner.execute(FOUND).outcome();
            if (size == FixtureRunner.MAX_BODY_BYTES) {
                assertEquals(size, assertInstanceOf(Observation.Response.class, outcome).body().length());
            } else {
                assertEquals(Observation.Problem.IO_ERROR, outcome);
            }
        }
    }

    @Test
    void timesOutOnAnIncompleteBodyEvenAfterReceivingHeaders() throws IOException, InterruptedException {
        var started = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var server = new ItemsFixture(exchange -> {
            try (exchange) {
                exchange.sendResponseHeaders(200, 2);
                exchange.getResponseBody().write('{');
                exchange.getResponseBody().flush();
                started.countDown();
                release.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        try (var runner = new FixtureRunner(server, Duration.ofSeconds(1))) {
            try {
                var observation = runner.execute(FOUND);
                assertEquals(0, started.getCount());
                assertEquals(Observation.Problem.TIMEOUT, observation.outcome());
            } finally {
                release.countDown();
            }
        }
    }
}
