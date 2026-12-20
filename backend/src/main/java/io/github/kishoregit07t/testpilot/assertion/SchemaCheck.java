package io.github.kishoregit07t.testpilot.assertion;

import java.util.Set;
import tools.jackson.databind.JsonNode;

/** Deliberately small JSON schema vocabulary. Unknown constraints never produce a pass. */
public final class SchemaCheck {
    public enum Result { MATCH, MISMATCH, UNSUPPORTED, NOT_DOCUMENTED }
    private static final Set<String> FIELDS = Set.of("type", "properties", "required", "items",
            "enum", "additionalProperties", "description", "example", "title", "nullable");

    private SchemaCheck() {}

    public static Result check(JsonNode schema, JsonNode value) {
        if (schema == null || schema.isNull()) return Result.NOT_DOCUMENTED;
        if (!supported(schema)) return Result.UNSUPPORTED;
        return matches(schema, value) ? Result.MATCH : Result.MISMATCH;
    }

    private static boolean supported(JsonNode schema) {
        if (!schema.isObject() || schema.properties().stream().anyMatch(e -> !FIELDS.contains(e.getKey()))) return false;
        if (schema.has("nullable") && !schema.get("nullable").isBoolean()) return false;
        if (schema.has("enum") && (!schema.get("enum").isArray() || schema.get("enum").isEmpty())) return false;
        if (schema.has("required")) {
            if (!schema.get("required").isArray()) return false;
            for (var key : schema.get("required")) if (!key.isString()) return false;
        }
        if (schema.has("additionalProperties") && !schema.get("additionalProperties").isBoolean()) return false;
        if (schema.has("properties")) {
            if (!schema.get("properties").isObject()) return false;
            for (var sub : schema.get("properties")) if (!supported(sub)) return false;
        }
        return switch (schema.path("type").asString("")) {
            case "object", "string", "number", "integer", "boolean" -> true;
            case "array" -> supported(schema.path("items"));
            default -> false;
        };
    }

    private static boolean matches(JsonNode schema, JsonNode value) {
        if (schema.has("enum")) {
            boolean found = false;
            for (var choice : schema.get("enum")) if (choice.equals(value)) found = true;
            if (!found) return false;
        }
        if (value.isNull()) return schema.path("nullable").asBoolean(false);
        return switch (schema.get("type").asString()) {
            case "integer" -> value.isIntegralNumber();
            case "number" -> value.isNumber();
            case "string" -> value.isString();
            case "boolean" -> value.isBoolean();
            case "array" -> {
                if (!value.isArray()) yield false;
                for (var element : value) if (!matches(schema.get("items"), element)) yield false;
                yield true;
            }
            case "object" -> {
                if (!value.isObject()) yield false;
                for (var key : schema.path("required")) if (!value.has(key.asString())) yield false;
                var properties = schema.path("properties");
                for (var field : value.properties()) {
                    var sub = properties.get(field.getKey());
                    if (sub == null ? !schema.path("additionalProperties").asBoolean(true)
                                    : !matches(sub, field.getValue())) yield false;
                }
                yield true;
            }
            default -> false;
        };
    }
}
