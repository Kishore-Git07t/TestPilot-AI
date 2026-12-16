package io.github.kishoregit07t.testpilot.fixture;

import java.io.IOException;
import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.Socket;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.json.JsonAssert.comparator;

class ItemsFixtureTests {
    @Test
    void servesTheSeededItemAndMissingItem() throws IOException, InterruptedException {
        try (var fixture = new ItemsFixture();
             var client = HttpClient.newBuilder()
                     .proxy(HttpClient.Builder.NO_PROXY)
                     .followRedirects(HttpClient.Redirect.NEVER)
                     .connectTimeout(Duration.ofSeconds(3))
                     .build()) {
            assertItem(client, fixture, 1, 200, "{\"id\":1,\"name\":\"Notebook\"}");
            assertItem(client, fixture, 2, 404, "{\"message\":\"Item not found\"}");
        }
    }

    private static void assertItem(HttpClient client, ItemsFixture fixture, int id,
                                   int status, String expectedJson) throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(fixture.itemUri(id)).timeout(Duration.ofSeconds(5)).GET().build();
        var response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(status, response.statusCode());
        assertEquals("application/json", response.headers().firstValue("Content-Type").orElseThrow());
        comparator(JsonCompareMode.STRICT).assertIsMatch(expectedJson, response.body());
    }

    @Test
    void closingFixtureStopsTheLoopbackListener() throws IOException {
        InetSocketAddress address;
        try (var fixture = new ItemsFixture(); var socket = new Socket(Proxy.NO_PROXY)) {
            var uri = fixture.itemUri(1);
            assertEquals("127.0.0.1", uri.getHost());
            address = new InetSocketAddress(uri.getHost(), uri.getPort());
            socket.connect(address, 5000);
        }
        try (var socket = new Socket(Proxy.NO_PROXY)) {
            assertThrows(ConnectException.class, () -> socket.connect(address, 5000));
        }
    }
}
