package io.github.kishoregit07t.testpilot.broader;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** Disposable servers. Only the test's closed set of calls can select a route or role. */
final class LocalApis implements AutoCloseable {
    static final String INITIAL = """
            {"id":1,"state":"new","lines":[{"sku":"A","quantity":1}]}""";
    static final String REPLACEMENT = """
            {"id":1,"state":"new","lines":[{"sku":"B","quantity":2},{"sku":"C","quantity":3}]}""";
    static final String UPDATE = """
            {"state":"shipped"}""";
    private static final String REPORT = """
            {"rows":[{"region":"north","total":2},{"region":"south","total":1.5}],"next":null}""";
    private static final String ERROR = """
            {"message":"Request failed"}""";
    private static final JsonMapper JSON = new JsonMapper();

    enum Call {
        CREATE("POST", "/orders", INITIAL), INVALID("POST", "/orders", "{}"),
        READ("GET", "/orders/1", ""), REPLACE("PUT", "/orders/1", REPLACEMENT),
        PATCH("PATCH", "/orders/1", UPDATE), DELETE("DELETE", "/orders/1", ""),
        READER, GUEST, ANONYMOUS, INVALID_IDENTITY, JWT;

        final String method;
        final String path;
        final String body;

        Call() { this("GET", "/reports", ""); }

        Call(String method, String path, String body) {
            this.method = method;
            this.path = path;
            this.body = body;
        }

        String contractPath() {
            return path.equals("/orders/1") ? "/orders/{id}" : path;
        }
    }

    enum Fault {
        NONE, WRONG_STATUS, SERVER_ERROR, MALFORMED, EMPTY, DUPLICATE_KEY, TRAILING_DATA,
        WRONG_TYPE, MISSING_FIELD, EXTRA_FIELD, BAD_ENUM, WRONG_MEDIA
    }

    record Reply(int status, String media, String body, boolean bearerChallenge) {}

    private final ReportJwt jwt;
    private final ReportJwt.Sample sample;
    private final String reader = "Bearer " + UUID.randomUUID();
    private final String guest = "Bearer " + UUID.randomUUID();
    private final HttpServer server;
    private final HttpClient client = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY)
            .followRedirects(HttpClient.Redirect.NEVER).connectTimeout(Duration.ofSeconds(2)).build();
    private String order;
    private int remaining = 24;

    LocalApis(Fault fault) throws IOException {
        this(fault, null, null);
    }

    LocalApis(ReportJwt.Sample sample, Clock clock) throws IOException, GeneralSecurityException {
        this(Fault.NONE, new ReportJwt(clock), sample);
    }

    private LocalApis(Fault fault, ReportJwt jwt, ReportJwt.Sample sample) throws IOException {
        this.jwt = jwt;
        this.sample = sample;
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/orders", this::orders);
        server.createContext("/reports", exchange -> reports(exchange, fault));
        server.start();
    }

    synchronized Reply send(Call call) throws Exception {
        if ((call == Call.JWT) != (jwt != null)) throw new IllegalArgumentException("Wrong fixture mode");
        if (remaining-- <= 0) throw new IllegalStateException("Request budget exhausted");
        var uri = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + call.path);
        var request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(3));
        switch (call) {
            case READER -> request.header("Authorization", reader);
            case GUEST -> request.header("Authorization", guest);
            case INVALID_IDENTITY -> request.header("Authorization", "Bearer " + UUID.randomUUID());
            case JWT -> {
                if (sample != ReportJwt.Sample.MISSING) request.header("Authorization", "Bearer " + jwt.token(sample));
            }
            default -> { }
        }
        if (!call.body.isEmpty()) request.header("Content-Type", "application/json");
        request.method(call.method, HttpRequest.BodyPublishers.ofString(call.body));
        var pending = client.sendAsync(request.build(), HttpResponse.BodyHandlers.limiting(
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8), 4096));
        try {
            var response = pending.get(4, TimeUnit.SECONDS);
            return new Reply(response.statusCode(), response.headers().firstValue("Content-Type").orElse(""),
                    response.body(), response.headers().firstValue("WWW-Authenticate").orElse("").equals("Bearer"));
        } finally {
            if (!pending.isDone()) pending.cancel(true);
        }
    }

    private void orders(HttpExchange exchange) throws IOException {
        try (exchange) {
            String path = exchange.getRequestURI().getRawPath();
            String method = exchange.getRequestMethod();
            String input = new String(exchange.getRequestBody().readNBytes(4097), StandardCharsets.UTF_8);
            if (path.equals("/orders") && method.equals("POST")) {
                if (!input.equals(INITIAL)) respond(exchange, 400, ERROR);
                else if (order != null) respond(exchange, 409, ERROR);
                else {
                    order = input;
                    respond(exchange, 201, order);
                }
                return;
            }
            if (!path.equals("/orders/1") || order == null) {
                respond(exchange, 404, ERROR);
                return;
            }
            switch (method) {
                case "GET" -> respond(exchange, 200, order);
                case "PUT" -> {
                    if (!input.equals(REPLACEMENT)) respond(exchange, 400, ERROR);
                    else {
                        order = input;
                        respond(exchange, 200, order);
                    }
                }
                case "PATCH" -> {
                    if (!input.equals(UPDATE)) respond(exchange, 400, ERROR);
                    else {
                        var stored = (ObjectNode) JSON.readTree(order);
                        stored.set("state", JSON.readTree(input).get("state"));
                        order = JSON.writeValueAsString(stored);
                        respond(exchange, 200, order);
                    }
                }
                case "DELETE" -> {
                    order = null;
                    respond(exchange, 204, "");
                }
                default -> respond(exchange, 405, ERROR);
            }
        }
    }

    private ReportJwt.Access access(HttpExchange exchange) {
        if (jwt != null) return jwt.verify(exchange.getRequestHeaders().get("Authorization"));
        String identity = exchange.getRequestHeaders().getFirst("Authorization");
        if (guest.equals(identity)) return ReportJwt.Access.FORBIDDEN;
        return reader.equals(identity) ? ReportJwt.Access.ALLOWED : ReportJwt.Access.INVALID;
    }

    private void reports(HttpExchange exchange, Fault fault) throws IOException {
        try (exchange) {
            var decision = access(exchange);
            if (!exchange.getRequestURI().getRawPath().equals("/reports") || !exchange.getRequestMethod().equals("GET")) {
                respond(exchange, 404, ERROR);
            } else if (decision == ReportJwt.Access.FORBIDDEN) {
                respond(exchange, 403, ERROR);
            } else if (decision != ReportJwt.Access.ALLOWED) {
                exchange.getResponseHeaders().set("WWW-Authenticate", "Bearer");
                respond(exchange, 401, ERROR);
            } else {
                switch (fault) {
                    case NONE -> respond(exchange, 200, REPORT);
                    case WRONG_STATUS -> respond(exchange, 403, REPORT);
                    case SERVER_ERROR -> respond(exchange, 500, ERROR);
                    case MALFORMED -> respond(exchange, 200, "{");
                    case EMPTY -> respond(exchange, 200, "");
                    case DUPLICATE_KEY -> respond(exchange, 200, REPORT.replace("1.5", "0,\"total\":1.5"));
                    case TRAILING_DATA -> respond(exchange, 200, REPORT + "{}");
                    case WRONG_TYPE -> respond(exchange, 200, REPORT.replace("1.5", "\"1.5\""));
                    case MISSING_FIELD -> respond(exchange, 200, REPORT.replace(",\"total\":1.5", ""));
                    case EXTRA_FIELD -> respond(exchange, 200, REPORT.replace("1.5", "1.5,\"extra\":0"));
                    case BAD_ENUM -> respond(exchange, 200, REPORT.replace("south", "west"));
                    case WRONG_MEDIA -> {
                        exchange.getResponseHeaders().set("Content-Type", "text/plain");
                        respond(exchange, 200, REPORT);
                    }
                }
            }
        }
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        if (exchange.getResponseHeaders().getFirst("Content-Type") == null && status != 204) {
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        }
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
        if (bytes.length > 0) exchange.getResponseBody().write(bytes);
    }

    @Override
    public void close() {
        server.stop(0);
        client.close();
        order = null;
    }
}
