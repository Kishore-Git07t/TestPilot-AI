package io.github.kishoregit07t.testpilot.assertion;

import io.github.kishoregit07t.testpilot.spec.Contract.Operation;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/** Only completed responses reach this check. Transport failures have no HTTP verdict. */
public record ResponseCheck(String schema, String verdict, String reason) {
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();

    public static ResponseCheck evaluate(Operation op, int expected, int actual, String media, String body) {
        var schema = op.responses().get(expected);
        if (schema == null) return new ResponseCheck("NOT_RUN", "UNVERIFIED", "Undocumented status");
        if (actual == 204 && !body.isEmpty()) {
            return new ResponseCheck("MISMATCH", "FAIL", "Unexpected body for 204");
        }
        SchemaCheck.Result result;
        if (schema.isNull()) {
            result = SchemaCheck.Result.NOT_DOCUMENTED;
        } else if (schema.has("unsupportedMedia")) {
            result = SchemaCheck.Result.UNSUPPORTED;
        } else if (!media.split(";", 2)[0].strip().equalsIgnoreCase("application/json")) {
            return new ResponseCheck("MISMATCH", "FAIL", "Expected JSON content type");
        } else {
            try {
                var value = JSON.readTree(body);
                if (value == null || value.isMissingNode()) {
                    return new ResponseCheck("MISMATCH", "FAIL", "Missing JSON body");
                }
                result = SchemaCheck.check(schema, value);
            } catch (JacksonException invalid) {
                return new ResponseCheck("MISMATCH", "FAIL", "Malformed JSON");
            }
        }
        if (expected != actual) return new ResponseCheck(result.name(), "FAIL", "Status differs");
        return switch (result) {
            case MATCH -> new ResponseCheck(result.name(), "PASS", "Status and schema match");
            case MISMATCH -> new ResponseCheck(result.name(), "FAIL", "Schema differs");
            case NOT_DOCUMENTED -> new ResponseCheck(result.name(), "PASS", "Status only");
            case UNSUPPORTED -> new ResponseCheck(result.name(), "UNVERIFIED", "Unsupported schema constraint");
        };
    }
}
