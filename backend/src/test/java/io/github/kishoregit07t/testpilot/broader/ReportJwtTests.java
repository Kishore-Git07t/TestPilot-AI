package io.github.kishoregit07t.testpilot.broader;

import io.github.kishoregit07t.testpilot.broader.ReportJwt.Access;
import io.github.kishoregit07t.testpilot.broader.ReportJwt.Sample;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import tools.jackson.databind.json.JsonMapper;

import static io.github.kishoregit07t.testpilot.broader.LocalApis.Call;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(20)
class ReportJwtTests {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
    private final ApiExamples examples = new ApiExamples();

    @ParameterizedTest
    @EnumSource(Sample.class)
    void verifyReportsOverLoopback(Sample sample) throws Exception {
        int expected = switch (sample) {
            case READER -> 200;
            case GUEST, NO_ROLE -> 403;
            default -> 401;
        };
        assertTrue(examples.operation(Call.JWT).secured());
        try (var api = new LocalApis(sample, CLOCK)) {
            var reply = examples.expect(api, Call.JWT, expected);
            assertEquals(expected == 401, reply.bearerChallenge());
            var body = new JsonMapper().readTree(reply.body());
            if (expected == 200) {
                assertEquals(2, body.path("rows").size());
            } else {
                assertFalse(body.has("rows"));
                assertTrue("Request failed".equals(body.path("message").asString("")),
                        "Return only a generic error without credential or parser details");
            }
        }
    }

    @Test
    void rejectForeignKeysAndAmbiguousHeaders() throws Exception {
        var issuer = new ReportJwt(CLOCK);
        var other = new ReportJwt(CLOCK);
        var valid = "Bearer " + issuer.token(Sample.READER);
        assertEquals(Access.ALLOWED, issuer.verify(List.of(valid)));
        assertEquals(Access.INVALID, other.verify(List.of(valid)));
        assertEquals(Access.INVALID, issuer.verify(List.of(valid, valid)));
        assertEquals(Access.INVALID, issuer.verify(List.of(valid + ".extra")));
        assertEquals(Access.INVALID, issuer.verify(List.of(valid + "=")));
        assertEquals(Access.INVALID, issuer.verify(List.of("Bearer " + "a".repeat(2048))));
    }

    @Test
    void cannotSwitchCredentialModesAtSendTime() throws Exception {
        try (var opaque = new LocalApis(LocalApis.Fault.NONE);
             var signed = new LocalApis(Sample.READER, CLOCK)) {
            assertThrows(IllegalArgumentException.class, () -> opaque.send(Call.JWT));
            assertThrows(IllegalArgumentException.class, () -> signed.send(Call.READER));
        }
    }
}
