package io.github.kishoregit07t.testpilot.planning;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class LocalModel {
    private static final URI ENDPOINT = URI.create("http://127.0.0.1:11439/api/generate");
    private final JsonMapper json = new JsonMapper();
    private final Semaphore slot = new Semaphore(1);
    private final HttpClient client = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY)
            .connectTimeout(Duration.ofSeconds(2)).followRedirects(HttpClient.Redirect.NEVER).build();

    public JsonNode generate(String prompt, String format) {
        if (!slot.tryAcquire()) throw new IllegalStateException("Local model busy");
        try {
            var payload = Map.of("model", "qwen2.5:1.5b", "stream", false, "prompt", prompt,
                    "format", json.readTree(format), "options", Map.of("temperature", 0, "seed", 7,
                            "num_ctx", 2048, "num_predict", 240, "num_thread", 2));
            var request = HttpRequest.newBuilder(ENDPOINT).timeout(Duration.ofSeconds(90))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload))).build();
            var task = client.sendAsync(request, BodyHandlers.limiting(BodyHandlers.ofString(), 65536));
            try {
                var reply = task.get(90, TimeUnit.SECONDS);
                if (reply.statusCode() != 200) throw new IOException();
                return json.readTree(json.readTree(reply.body()).path("response").asString(""));
            } finally {
                if (!task.isDone()) task.cancel(true);
            }
        } catch (Exception ex) {
            if (ex instanceof InterruptedException) Thread.currentThread().interrupt();
            throw new IllegalStateException("Local Qwen unavailable or returned invalid output");
        } finally {
            slot.release();
        }
    }
}
