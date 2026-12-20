package io.github.kishoregit07t.testpilot.fixture;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;

public final class ItemsFixture implements AutoCloseable {
    private final HttpServer server;

    public ItemsFixture() throws IOException {
        this(exchange -> handle(exchange, false));
    }

    // Tests can vary the server's response without changing its bind address.
    ItemsFixture(HttpHandler handler) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/items/", handler);
        server.start();
    }

    public URI itemUri(int id) {
        return URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/items/" + id);
    }

    static void handle(HttpExchange exchange, boolean simulateDefect) throws IOException {
        try (exchange) {
            if (!"GET".equals(exchange.getRequestMethod())) {
                exchange.getResponseHeaders().set("Allow", "GET");
                exchange.sendResponseHeaders(405, -1);
                return;
            }

            boolean found = "/items/1".equals(exchange.getRequestURI().getRawPath());
            String json = found ? "{\"id\":1,\"name\":\"Notebook\"}" : "{\"message\":\"Item not found\"}";
            byte[] body = json.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(found || simulateDefect ? 200 : 404, body.length);
            exchange.getResponseBody().write(body);
        }
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
