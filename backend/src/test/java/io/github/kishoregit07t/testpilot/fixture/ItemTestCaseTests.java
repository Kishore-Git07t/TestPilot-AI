package io.github.kishoregit07t.testpilot.fixture;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.config.YamlMapFactoryBean;
import org.springframework.core.io.ClassPathResource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemTestCaseTests {
    @Test
    void definesTwoFixedScenarios() {
        var cases = ItemTestCase.CASES;
        assertEquals(2, cases.size());
        assertEquals("item-found", cases.getFirst().caseId());
        assertEquals(1, cases.getFirst().itemId());
        assertEquals(200, cases.getFirst().expectedStatus());
        assertEquals("item-missing", cases.getLast().caseId());
        assertEquals(2, cases.getLast().itemId());
        assertEquals(404, cases.getLast().expectedStatus());
        assertThrows(UnsupportedOperationException.class, cases::clear);
    }

    @Test
    void bothReferencesResolveToDocumentedGetResponses() {
        var yaml = new YamlMapFactoryBean();
        yaml.setResources(new ClassPathResource("contracts/items.yaml"));
        var contract = yaml.getObject();
        for (var scenario : ItemTestCase.CASES) {
            assertEquals("GET", scenario.method());
            assertEquals("contracts/items.yaml#/paths/~1items~1{id}/get/responses/"
                    + scenario.expectedStatus(), scenario.contractReference());
            Object node = contract;
            String pointer = scenario.contractReference().split("#/")[1];
            for (String token : pointer.split("/")) {
                node = assertInstanceOf(Map.class, node).get(token.replace("~1", "/"));
            }
            assertTrue(assertInstanceOf(Map.class, node).containsKey("content"));
        }
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "contracts/items.yaml#/paths/~1items~1{id}/get/responses/404"})
    void rejectsMissingOrMismatchedSource(String reference) {
        assertThrows(IllegalArgumentException.class,
                () -> new ItemTestCase("invalid", "GET", 1, 200, reference));
    }

    @Test
    void rejectsBlankIdAndUndocumentedStatus() {
        var source = ItemTestCase.CASES.getFirst().contractReference();
        assertThrows(IllegalArgumentException.class, () -> new ItemTestCase(" ", "GET", 1, 200, source));
        assertThrows(IllegalArgumentException.class, () -> new ItemTestCase("invalid", "GET", 1, 201,
                "contracts/items.yaml#/paths/~1items~1{id}/get/responses/201"));
    }

    @Test
    void rejectsUnsupportedMethod() {
        assertThrows(IllegalArgumentException.class,
                () -> new ItemTestCase("invalid", "POST", 1, 200, ItemTestCase.CASES.getFirst().contractReference()));
    }
}
