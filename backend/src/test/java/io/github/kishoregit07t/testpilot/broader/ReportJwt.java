package io.github.kishoregit07t.testpilot.broader;

import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.time.Clock;
import java.util.Base64;
import java.util.List;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static java.nio.charset.StandardCharsets.US_ASCII;

/** Test-only RS256 profile for one disposable Reports server. No user-supplied key or URL. */
final class ReportJwt {
    enum Sample {
        READER, GUEST, NO_ROLE, MISSING, MALFORMED, EXPIRED, EXPIRES_NOW, NOT_YET_VALID,
        NO_EXPIRY, TEXT_EXPIRY, WRONG_ISSUER, WRONG_AUDIENCE, WRONG_KEY, CHANGED_PAYLOAD,
        CHANGED_SIGNATURE, WRONG_ALGORITHM, UNSIGNED
    }

    enum Access { INVALID, FORBIDDEN, ALLOWED }

    private static final String ISSUER = "urn:testpilot:local";
    private static final String AUDIENCE = "reports";
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private final KeyPair keys;
    private final Clock clock;

    ReportJwt(Clock clock) throws GeneralSecurityException {
        this.clock = clock;
        keys = newKeys();
    }

    private static KeyPair newKeys() throws GeneralSecurityException {
        var generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair();
    }

    private static String encode(JsonNode node) {
        return ENCODER.encodeToString(JSON.writeValueAsBytes(node));
    }

    // Synthetic input is created at send time. Never include it in test names, findings or errors.
    String token(Sample sample) throws GeneralSecurityException {
        if (sample == Sample.MALFORMED) return "invalid";
        long now = clock.instant().getEpochSecond();
        var header = JSON.createObjectNode().put("alg", "RS256").put("typ", "JWT");
        var claims = JSON.createObjectNode().put("iss", ISSUER).put("aud", AUDIENCE)
                .put("sub", "fixture-user").put("role", "reader").put("exp", now + 120).put("nbf", now - 60);
        switch (sample) {
            case GUEST, CHANGED_PAYLOAD -> claims.put("role", "guest");
            case NO_ROLE -> claims.remove("role");
            case EXPIRED -> claims.put("exp", now - 1);
            case EXPIRES_NOW -> claims.put("exp", now);
            case NOT_YET_VALID -> claims.put("nbf", now + 60);
            case NO_EXPIRY -> claims.remove("exp");
            case TEXT_EXPIRY -> claims.put("exp", Long.toString(now + 120));
            case WRONG_ISSUER -> claims.put("iss", "urn:testpilot:other");
            case WRONG_AUDIENCE -> claims.put("aud", "orders");
            case WRONG_ALGORITHM -> header.put("alg", "RS512");
            case UNSIGNED -> header.put("alg", "none");
            case MISSING -> throw new IllegalArgumentException("Missing identity has no token");
            default -> { }
        }
        String input = encode(header) + "." + encode(claims);
        if (sample == Sample.UNSIGNED) return input + ".";
        var signer = Signature.getInstance("SHA256withRSA");
        signer.initSign(sample == Sample.WRONG_KEY ? newKeys().getPrivate() : keys.getPrivate());
        signer.update(input.getBytes(US_ASCII));
        var signature = signer.sign();
        if (sample == Sample.CHANGED_SIGNATURE) signature[0] ^= 1;
        if (sample == Sample.CHANGED_PAYLOAD) {
            input = encode(header) + "." + encode(claims.put("role", "reader"));
        }
        return input + "." + ENCODER.encodeToString(signature);
    }

    Access verify(List<String> headers) {
        if (headers == null || headers.size() != 1) return Access.INVALID;
        String value = headers.getFirst();
        if (value.length() > 2048 || !value.startsWith("Bearer ")) return Access.INVALID;
        String[] parts = value.substring(7).split("\\.", -1);
        if (parts.length != 3) return Access.INVALID;
        try {
            var verifier = Signature.getInstance("SHA256withRSA");
            verifier.initVerify(keys.getPublic());
            verifier.update((parts[0] + "." + parts[1]).getBytes(US_ASCII));
            if (!verifier.verify(decode(parts[2]))) return Access.INVALID;

            var header = JSON.readTree(decode(parts[0]));
            if (header.size() != 2 || !"RS256".equals(header.path("alg").asString(""))
                    || !"JWT".equals(header.path("typ").asString(""))) return Access.INVALID;
            var claims = JSON.readTree(decode(parts[1]));
            long now = clock.instant().getEpochSecond();
            if (!ISSUER.equals(claims.path("iss").asString("")) || !AUDIENCE.equals(claims.path("aud").asString(""))
                    || !claims.path("sub").isString() || claims.path("sub").asString().isBlank()
                    || !seconds(claims.path("exp")) || now >= claims.get("exp").longValue()
                    || !seconds(claims.path("nbf")) || now < claims.get("nbf").longValue()) return Access.INVALID;
            return "reader".equals(claims.path("role").asString("")) ? Access.ALLOWED : Access.FORBIDDEN;
        } catch (GeneralSecurityException | IllegalArgumentException | JacksonException invalid) {
            return Access.INVALID;
        }
    }

    private static boolean seconds(JsonNode node) {
        return node.isInt() || node.isLong();
    }

    private static byte[] decode(String part) {
        byte[] bytes = Base64.getUrlDecoder().decode(part);
        if (part.isEmpty() || !ENCODER.encodeToString(bytes).equals(part)) {
            throw new IllegalArgumentException("Invalid compact encoding");
        }
        return bytes;
    }
}
