package io.github.kishoregit07t.testpilot;

import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class WorkspaceTests {
    @LocalServerPort int port;
    private final JsonMapper json = new JsonMapper();

    private HttpResponse<String> post(HttpClient client, String path, byte[] bytes) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/projects" + path))
                .header("Content-Type", "application/octet-stream").header("X-TestPilot", "local")
                .timeout(Duration.ofSeconds(10)).POST(HttpRequest.BodyPublishers.ofByteArray(bytes)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpClient browser() {
        return HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).cookieHandler(new CookieManager()).build();
    }

    @Test
    void uploadAndPlanAreSessionScoped() throws Exception {
        try (var owner = browser(); var other = browser()) {
            assertEquals(400, post(owner, "?name=Bad", "{}".getBytes()).statusCode());
            var created = post(owner, "?name=Items", PlanningTests.sample());
            assertEquals(200, created.statusCode());
            var id = json.readTree(created.body()).get("id").asString();
            String plan = "/" + id + "/plan?operation=0&ai=false";
            assertEquals(404, post(other, plan, new byte[0]).statusCode());
            var result = post(owner, plan, new byte[0]);
            assertEquals(200, result.statusCode());
            assertEquals(2, json.readTree(result.body()).get("scenarios").size());
            String runs = "/" + id + "/runs";
            assertEquals(400, post(owner, runs + "?target=UNKNOWN", new byte[0]).statusCode());
            var run = post(owner, runs + "?target=LOCAL", new byte[0]);
            assertEquals(200, run.statusCode());
            var data = json.readTree(run.body());
            assertEquals("PASS", data.get("findings").get(1).get("verdict").asString());
            var lookup = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port +
                    "/api/projects" + runs + "/" + data.get("id").asString())).build();
            assertEquals(200, owner.send(lookup, HttpResponse.BodyHandlers.discarding()).statusCode());
            assertEquals(404, other.send(lookup, HttpResponse.BodyHandlers.discarding()).statusCode());
            var unsafe = HttpRequest.newBuilder(lookup.uri()).POST(HttpRequest.BodyPublishers.noBody()).build();
            assertEquals(403, owner.send(unsafe, HttpResponse.BodyHandlers.discarding()).statusCode());
        }
    }
}
