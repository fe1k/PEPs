package peps.peps_back.security;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link JwtUtil}.
 *
 * @author Franco Valdebenito
 * @version 1.0
 */
class JwtUtilTest {

    @Test
    void generateToken_WithValidUser_ShouldEmbedExpectedClaimsAnd30MinuteExpiry() {
        String token = JwtUtil.generateToken(7L, "soigneur_ara", "ROLE_SOIGNEUR");

        assertNotNull(token);
        assertEquals(3, token.split("\\.").length);

        Claims claims = JwtUtil.validateToken(token);
        assertNotNull(claims);
        assertEquals("soigneur_ara", claims.getSubject());
        assertEquals(7L, claims.get("userId", Long.class));
        assertEquals("ROLE_SOIGNEUR", claims.get("role", String.class));
        assertNull(claims.get("permission"), "Legacy 'permission' claim must not be present (ENF09)");

        long issuedAtMs = claims.getIssuedAt().getTime();
        long expirationMs = claims.getExpiration().getTime();
        assertEquals(30 * 60 * 1000L, expirationMs - issuedAtMs,
                "Token lifetime must be exactly 30 minutes (ENF08)");
    }

    @Test
    void generateExpiredToken_ShouldCreateTokenRejectedByValidation() {
        String expiredToken = JwtUtil.generateExpiredToken("admin");

        assertNotNull(expiredToken);
        assertNull(JwtUtil.validateToken(expiredToken),
                "Expired logout token must fail validation and return null");
    }

    @Test
    void validateToken_WithNullBlankOrMalformedToken_ShouldReturnNull() {
        assertNull(JwtUtil.validateToken(null));
        assertNull(JwtUtil.validateToken("   "));
        assertNull(JwtUtil.validateToken("not.a.valid.jwt.token"));
    }

    @Test
    void validateToken_WhenPayloadIsTampered_ShouldRejectSignatureAndReturnNull() {
        String validToken = JwtUtil.generateToken(5L, "chercheur1", "ROLE_CHERCHEUR");
        String[] parts = validToken.split("\\.");

        // Simulate an attacker escalating privileges in the Base64Url payload
        String forgedPayloadJson = "{\"sub\":\"chercheur1\",\"userId\":5,\"role\":\"ROLE_ADMIN\"}";
        String forgedPayloadBase64 = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(forgedPayloadJson.getBytes(StandardCharsets.UTF_8));

        String tamperedToken = parts[0] + "." + forgedPayloadBase64 + "." + parts[2];

        assertTrue(tamperedToken.contains(forgedPayloadBase64));
        assertNull(JwtUtil.validateToken(tamperedToken),
                "Token with forged payload must fail HMAC-SHA256 verification");
    }
}