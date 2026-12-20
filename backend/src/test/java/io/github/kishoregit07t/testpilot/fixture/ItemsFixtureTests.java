package io.github.kishoregit07t.testpilot.fixture;

import java.io.IOException;
import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.Socket;

import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.json.JsonAssert.comparator;

class ItemsFixtureTests {
    @Test
    void servesTheSeededItemAndMissingItem() throws IOException, InterruptedException {
        try (var runner = new FixtureRunner()) {
            assertItem(runner, ItemTestCase.CASES.getFirst(), 200, "{\"id\":1,\"name\":\"Notebook\"}");
            assertItem(runner, ItemTestCase.CASES.getLast(), 404, "{\"message\":\"Item not found\"}");
        }
    }

    private static void assertItem(FixtureRunner runner, ItemTestCase testCase,
                                   int status, String expectedJson) throws InterruptedException {
        var observation = runner.execute(testCase);
        assertEquals(testCase, observation.testCase());
        assertTrue(observation.elapsed().isPositive());
        var response = assertInstanceOf(Observation.Response.class, observation.outcome());
        assertEquals(status, response.status());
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
