package io.github.kishoregit07t.testpilot.fixture;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import io.github.kishoregit07t.testpilot.fixture.Observation.Problem;

/** Owns one loopback fixture and a budget of one request per approved case. */
public final class FixtureRunner implements AutoCloseable {
    static final int MAX_BODY_BYTES = 4096;
    private final Set<ItemTestCase> remaining = new HashSet<>(ItemTestCase.CASES);
    private final ItemsFixture fixture;
    private final Duration timeout;
    private final HttpClient client = HttpClient.newBuilder()
            .proxy(HttpClient.Builder.NO_PROXY)
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(Duration.ofSeconds(3))
            .build();

    public FixtureRunner() throws IOException {
        this(false);
    }

    public FixtureRunner(boolean simulateDefect) throws IOException {
        this(new ItemsFixture(exchange -> ItemsFixture.handle(exchange, simulateDefect)), Duration.ofSeconds(5));
    }

    FixtureRunner(ItemsFixture fixture, Duration timeout) {
        this.fixture = fixture;
        this.timeout = timeout;
    }

    public synchronized Observation execute(ItemTestCase testCase) throws InterruptedException {
        long start = System.nanoTime();
        // Match the entire record before deriving the URI, including the ID and contract reference.
        var outcome = remaining.remove(testCase) ? send(testCase.itemId()) : Problem.BLOCKED;
        return new Observation(testCase, Duration.ofNanos(System.nanoTime() - start), outcome);
    }

    private Observation.Outcome send(int itemId) throws InterruptedException {
        var request = HttpRequest.newBuilder(fixture.itemUri(itemId)).GET().timeout(timeout).build();
        var handler = BodyHandlers.limiting(BodyHandlers.ofString(StandardCharsets.UTF_8), MAX_BODY_BYTES);
        var pending = client.sendAsync(request, handler);
        try {
            // Cover stalled bodies too, even if the server already sent headers.
            var response = pending.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
            return new Observation.Response(response.statusCode(), response.headers(), response.body());
        } catch (TimeoutException e) {
            return Problem.TIMEOUT;
        } catch (ExecutionException e) {
            if (e.getCause() instanceof HttpTimeoutException) {
                return Problem.TIMEOUT;
            }
            if (e.getCause() instanceof IOException) {
                // Includes the JDK body limit. Do not retain partial content or raw exception text.
                return Problem.IO_ERROR;
            }
            throw new IllegalStateException("Unexpected HTTP client failure", e.getCause());
        } finally {
            if (!pending.isDone()) {
                pending.cancel(true);
            }
        }
    }

    @Override
    public synchronized void close() {
        remaining.clear();
        fixture.close();
        client.close();
    }
}
