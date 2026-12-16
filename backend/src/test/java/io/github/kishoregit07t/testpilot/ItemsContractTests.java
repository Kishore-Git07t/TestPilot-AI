package io.github.kishoregit07t.testpilot;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlMapFactoryBean;
import org.springframework.core.io.ClassPathResource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemsContractTests {
    @Test
    void documentsTheFixtureInputsAndBothJsonResponses() {
        var yaml = new YamlMapFactoryBean();
        yaml.setResources(new ClassPathResource("contracts/items.yaml"));
        var contract = yaml.getObject();
        assertEquals("3.0.3", contract.get("openapi"));
        var get = objectAt(contract, "paths", "/items/{id}", "get");
        assertEquals(List.of(Map.of("name", "id", "in", "path", "required", true,
                "schema", Map.of("type", "integer"))), get.get("parameters"));

        var success = objectAt(get, "responses", "200", "content", "application/json");
        assertResponse(success, Map.of("id", "integer", "name", "string"),
                Map.of("id", 1, "name", "Notebook"));
        var missing = objectAt(get, "responses", "404", "content", "application/json");
        assertResponse(missing, Map.of("message", "string"), Map.of("message", "Item not found"));
    }

    private static void assertResponse(Map<?, ?> response, Map<String, String> types,
                                       Map<String, Object> example) {
        var schema = objectAt(response, "schema");
        assertEquals("object", schema.get("type"));
        var required = assertInstanceOf(List.class, schema.get("required"));
        assertEquals(types.size(), required.size());
        for (var field : types.entrySet()) {
            assertTrue(required.contains(field.getKey()), field.getKey());
            assertEquals(field.getValue(), objectAt(schema, "properties", field.getKey()).get("type"));
        }
        assertEquals(example, response.get("example"));
    }

    private static Map<?, ?> objectAt(Map<?, ?> object, String... path) {
        for (String key : path) {
            object = assertInstanceOf(Map.class, object.get(key), key);
        }
        return object;
    }
}
