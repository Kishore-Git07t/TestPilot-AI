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
    void ordersRequireOneFreshApprovalForTheCurrentDemoAndSession() throws Exception {
        try (var owner = browser(); var other = browser();
             var stream = getClass().getResourceAsStream("/contracts/orders.yaml")) {
            byte[] empty = new byte[0];
            assertNotNull(stream);
            var upload = json.readTree(post(owner, "?name=Orders", stream.readAllBytes()).body());
            assertTrue(upload.get("orderSteps").isEmpty());
            assertEquals(400, post(owner, "/" + upload.get("id").asString() + "/orders/review", empty).statusCode());
            var demo = json.readTree(post(owner, "/orders-demo", empty).body());
            assertEquals(13, demo.get("orderSteps").size());
            String project = "/" + demo.get("id").asString();
            String orders = project + "/orders/";
            assertEquals(404, post(other, orders + "review", empty).statusCode());
            assertEquals(400, post(owner, project + "/plan?operation=0&ai=false", empty).statusCode());
            assertEquals(400, post(owner, project + "/runs?target=LOCAL", empty).statusCode());
            assertEquals(400, post(owner, orders + "confirm", empty).statusCode());
            assertEquals(400, post(owner, orders + "review?target=other", empty).statusCode());
            String first = json.readTree(post(owner, orders + "review", empty).body()).get("ticket").asString();
            assertEquals(200, post(owner, orders + "cancel", ("cancel:" + first).getBytes()).statusCode());
            assertEquals(400, post(owner, orders + "confirm", ("approve:" + first).getBytes()).statusCode());
            String ticket = json.readTree(post(owner, orders + "review", empty).body()).get("ticket").asString();
            byte[] approval = ("approve:" + ticket).getBytes();
            assertEquals(404, post(other, orders + "confirm", approval).statusCode());
            assertEquals(400, post(owner, orders + "confirm?method=POST", approval).statusCode());
            assertEquals(400, post(owner, orders + "confirm", ("approve:" + ticket + "x").getBytes()).statusCode());
            var response = post(owner, orders + "confirm", approval);
            assertEquals(200, response.statusCode());
            assertFalse(response.body().contains(ticket));
            var run = json.readTree(response.body());
            assertEquals("LOCAL_ORDERS", run.get("target").asString());
            var findings = run.get("findings");
            int[] expected = {400, 201, 409, 200, 200, 200, 200, 200, 204, 404, 404, 404, 404};
            assertEquals(expected.length, findings.size());
            for (int i = 0; i < expected.length; i++) {
                var finding = findings.get(i);
                var reviewed = demo.get("orderSteps").get(i);
                assertEquals(expected[i], reviewed.get("expected").intValue());
                assertEquals(demo.get("scenarios").get(i), finding.get("scenario"));
                assertEquals(expected[i], finding.get("actual").intValue());
                assertEquals("PASS", finding.get("verdict").asString());
                assertEquals(expected[i] == 204 ? "NOT_DOCUMENTED" : "MATCH", finding.get("schema").asString());
                if (expected[i] >= 400) {
                    var error = json.readTree(finding.get("body").asString());
                    assertEquals(1, error.size());
                    assertTrue(error.get("message").isString());
                }
            }
            assertEquals(findings.get(1).get("body"), findings.get(3).get("body"));
            assertEquals("shipped", json.readTree(findings.get(7).get("body").asString()).get("state").asString());
            assertEquals(400, post(owner, orders + "confirm", approval).statusCode());
            var history = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/projects" + project + "/runs")).build();
            assertEquals(1, json.readTree(owner.send(history, HttpResponse.BodyHandlers.ofString()).body()).size());
        }
    }

    @Test
    void samplesUseTheContractWithoutRecordingOrEchoingInput() throws Exception {
        try (var owner = browser(); var other = browser();
             var stream = getClass().getResourceAsStream("/contracts/orders.yaml")) {
            assertNotNull(stream);
            var project = json.readTree(post(owner, "?name=Orders", stream.readAllBytes()).body());
            assertEquals(-1, project.get("fixtureOperation").intValue());
            String path = "/" + project.get("id").asString();
            String sample = path + "/sample?operation=0&expected=201&actual=201";
            byte[] order = """
                    {"id":1,"state":"new","lines":[{"sku":"synthetic-marker","quantity":2}]}""".getBytes();
            assertEquals(404, post(other, sample, order).statusCode());
            var checked = post(owner, sample, order);
            assertEquals(200, checked.statusCode());
            assertFalse(checked.body().contains("synthetic-marker"));
            var result = json.readTree(checked.body());
            assertEquals("#/paths/~1orders/post/responses/201", result.path("source").asString());
            assertEquals("PASS", result.at("/check/verdict").asString());
            assertEquals("FAIL", json.readTree(post(owner, sample, "{}".getBytes()).body()).at("/check/verdict").asString());
            assertEquals("Malformed JSON", json.readTree(post(owner, sample, "{".getBytes()).body()).at("/check/reason").asString());
            var mismatch = post(owner, sample.replace("actual=201", "actual=409"), order);
            assertEquals("Status differs", json.readTree(mismatch.body()).at("/check/reason").asString());
            for (var invalid : new String[]{ "operation=9&expected=201&actual=201",
                    "operation=0&expected=202&actual=201", "operation=0&expected=201&actual=600" }) {
                assertEquals(400, post(owner, path + "/sample?" + invalid, order).statusCode());
            }
            assertEquals(400, post(owner, sample, new byte[]{(byte) 0xff}).statusCode());
            assertEquals(400, post(owner, sample, new byte[4097]).statusCode());
            assertEquals(200, post(owner, sample, ("{}" + " ".repeat(4094)).getBytes()).statusCode());
            var history = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port +
                    "/api/projects" + path + "/runs")).build();
            assertEquals("[]", owner.send(history, HttpResponse.BodyHandlers.ofString()).body());
        }
    }

    @Test
    void protectedOperationAllowsSyntheticChecksOnlyAndFlagsUnsupportedConstraints() throws Exception {
        try (var owner = browser()) {
            String contract = new String(PlanningTests.sample()).replace("type: string",
                    "type: string\n                    minLength: 2") + "\nsecurity: [{localBearer: []}]\n";
            var project = json.readTree(post(owner, "?name=Protected", contract.getBytes()).body());
            assertEquals(-1, project.get("fixtureOperation").intValue());
            String sample = "/" + project.get("id").asString() + "/sample?operation=0&expected=200&actual=200";
            var response = post(owner, sample, """
                    {"id":1,"name":"Notebook"}""".getBytes());
            assertEquals("UNVERIFIED", json.readTree(response.body()).at("/check/verdict").asString());
            var unguarded = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/projects" + sample))
                    .header("Content-Type", "application/octet-stream").POST(HttpRequest.BodyPublishers.noBody()).build();
            assertEquals(403, owner.send(unguarded, HttpResponse.BodyHandlers.discarding()).statusCode());
        }
    }

    @Test
    void uploadAndPlanAreSessionScoped() throws Exception {
        try (var owner = browser(); var other = browser()) {
            assertEquals(400, post(owner, "?name=Bad", "{}".getBytes()).statusCode());
            var created = post(owner, "?name=Items", PlanningTests.sample());
            assertEquals(200, created.statusCode());
            assertEquals(0, json.readTree(created.body()).get("fixtureOperation").intValue());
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
