package peps.peps_back.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

/**
 * Utility class for generating and validating HMAC-SHA256 signed JSON Web Tokens (JWT)
 * stored in HttpOnly cookies.
 *
 * <p>Standardized token claims: </p>
 * <ul>
 *   <li>{@code sub}: unique user login</li>
 *   <li>{@code userId}: database primary key ({@code Long})</li>
 *   <li>{@code role}: RBAC role ({@code ROLE_ADMIN}, {@code ROLE_SOIGNEUR}, {@code ROLE_CHERCHEUR})</li>
 *   <li>{@code iat}: issued-at timestamp</li>
 *   <li>{@code exp}: expiration timestamp ({@value #LOGIN_EXPIRY_MINUTES} minutes after {@code iat})</li>
 * </ul>
 *
 * @author Franco Valdebenito
 * @version 2.0
 */
public final class JwtUtil {

    /** Session duration in minutes enforced by security requirement ENF08. */
    public static final long LOGIN_EXPIRY_MINUTES = 30L;

    /** Token lifetime for an authenticated user session - 30 minutes in milliseconds. */
    public static final long LOGIN_EXPIRY_MS = LOGIN_EXPIRY_MINUTES * 60L * 1000L;

    /** HttpOnly cookie name used across the web application. */
    public static final String COOKIE_NAME = "jwt";

    private static final SecretKey SECRET_KEY = buildKey();

    private JwtUtil() {
        // Utility class - prevent instantiation
    }

    private static SecretKey buildKey() {
        String secret = System.getenv("JWT_SECRET");
        if (secret == null || secret.isBlank()) {
            // Development/test fallback - NOT secure for production (change .env)
            // (>= 256 bits required for HS256)
            secret = "PEPs_DEV_SECRET_CHANGE_ME_IN_PROD_32chars!!";
        }
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Generates a signed HS256 JWT token for an authenticated user with a 30-minute lifetime.
     *
     * @param userId database user identifier
     * @param login  unique username stored as JWT subject
     * @param role   RBAC role ({@code ROLE_ADMIN}, {@code ROLE_SOIGNEUR}, or {@code ROLE_CHERCHEUR})
     * @return compact signed JWT string
     */
    public static String generateToken(long userId, String login, String role) {
        Instant now = Instant.now();
        return Jwts.builder()
                .setSubject(login)
                .claim("userId", userId)
                .claim("role", role)
                .setIssuedAt(Date.from(now))
                .setExpiration(Date.from(now.plusMillis(LOGIN_EXPIRY_MS)))
                .signWith(SECRET_KEY, SignatureAlgorithm.HS256)
                .compact();
    }

    /**
     * Generates an immediately expired JWT token (epoch 1970-01-01) used during logout
     * to invalidate any in-flight requests before the browser clears the cookie.
     *
     * @param login unique username
     * @return compact expired JWT string
     */
    public static String generateExpiredToken(String login) {
        Instant past = Instant.EPOCH;
        return Jwts.builder()
                .setSubject(login)
                .setIssuedAt(Date.from(past))
                .setExpiration(Date.from(past))
                .signWith(SECRET_KEY, SignatureAlgorithm.HS256)
                .compact();
    }

    /**
     * Parses and validates a raw JWT string, verifying both its HMAC signature and expiration.
     *
     * @param token raw JWT string extracted from the {@value #COOKIE_NAME} cookie
     * @return parsed {@link Claims} if valid and active, or {@code null} if missing,
     *         malformed, tampered with, or expired
     */
    public static Claims validateToken(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        try {
            return Jwts.parserBuilder()
                    .setSigningKey(SECRET_KEY)
                    .build()
                    .parseClaimsJws(token)
                    .getBody();
        } catch (JwtException | IllegalArgumentException e) {
            return null;
        }
    }
}