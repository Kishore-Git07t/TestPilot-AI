package io.github.kishoregit07t.testpilot.execution;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** One isolated server and client. Callers cannot supply a URL, method, payload or headers. */
final class OrderFixture implements AutoCloseable {
    private final HttpServer server;
    private final String proof = UUID.randomUUID().toString();
    private final HttpClient client = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY)
            .connectTimeout(Duration.ofSeconds(2)).followRedirects(HttpClient.Redirect.NEVER).build();
    private final JsonMapper json = new JsonMapper();
    private ObjectNode order;
    private int next;

    OrderFixture() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 1);
        server.createContext("/orders", this::handle);
        server.start();
    }

    HttpResponse<String> sendNext() throws IOException, InterruptedException {
        if (next >= OrderPlan.STEPS.size()) throw new IllegalStateException("No requests remaining");
        var step = OrderPlan.STEPS.get(next++);
        var uri = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + step.path());
        var request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(3))
                .header("X-Fixture", proof)
                .method(step.method(), HttpRequest.BodyPublishers.ofString(step.body()));
        if (!step.body().isEmpty()) request.header("Content-Type", "application/json");
        var pending = client.sendAsync(request.build(), HttpResponse.BodyHandlers.limiting(
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8), 4096));
        try {
            return pending.get(4, TimeUnit.SECONDS);
        } catch (ExecutionException | TimeoutException failed) {
            throw new IOException("Local order request incomplete");
        } finally {
            if (!pending.isDone()) pending.cancel(true);
        }
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            if (!proof.equals(exchange.getRequestHeaders().getFirst("X-Fixture"))) {
                exchange.sendResponseHeaders(403, -1);
                return;
            }
            String path = exchange.getRequestURI().toString();
            String method = exchange.getRequestMethod();
            String body = new String(exchange.getRequestBody().readNBytes(4097), StandardCharsets.UTF_8);
            if (path.equals("/orders") && method.equals("POST")) {
                if (!body.equals(OrderPlan.INITIAL) && !body.equals(OrderPlan.REPLACEMENT)) {
                    reply(exchange, 400, "{\"message\":\"Invalid order\"}");
                } else if (order != null) {
                    reply(exchange, 409, "{\"message\":\"Order already exists\"}");
                } else {
                    order = (ObjectNode) json.readTree(body);
                    reply(exchange, 201, order.toString());
                }
                return;
            }
            if (!path.equals("/orders/1") || order == null) {
                reply(exchange, 404, "{\"message\":\"Order not found\"}");
                return;
            }
            if (method.equals("DELETE") && body.isEmpty()) {
                order = null;
                exchange.sendResponseHeaders(204, -1);
                return;
            }
            if (method.equals("PUT") && body.equals(OrderPlan.REPLACEMENT)) {
                order = (ObjectNode) json.readTree(body);
            } else if (method.equals("PATCH") && body.equals(OrderPlan.PATCH)) {
                order.set("state", json.readTree(body).get("state"));
            } else if (!method.equals("GET") || !body.isEmpty()) {
                exchange.sendResponseHeaders(400, -1);
                return;
            }
            reply(exchange, 200, order.toString());
        }
    }

    private static void reply(HttpExchange exchange, int status, String body) throws IOException {
        var bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }

    @Override
    public void close() {
        next = OrderPlan.STEPS.size();
        server.stop(0);
        client.shutdownNow();
        order = null;
    }
}
