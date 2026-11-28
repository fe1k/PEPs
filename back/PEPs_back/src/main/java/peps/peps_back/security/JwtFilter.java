package peps.peps_back.security;

import io.jsonwebtoken.Claims;

import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Security Servlet Filter acting as the central authentication Policy Enforcement Point
 * before requests reach Spring MVC controllers.
 *
 * <p>Authentication channels supported:</p>
 * <ol>
 *   <li><b>Public endpoints:</b> {@code POST /auth/login}, {@code POST /auth/logout},
 *       {@code GET /health} and {@code OPTIONS} preflight requests bypass authentication.</li>
 *   <li><b>Machine-to-Machine (IoT / External System):</b> Scoped ingestion and device
 *       endpoints accept an {@code X-API-KEY} header validated against {@code IOT_API_KEY}.</li>
 *   <li><b>Human Web Sessions:</b> All protected endpoints require a valid
 *       signed JWT stored in the {@code HttpOnly} {@value JwtUtil#COOKIE_NAME} cookie.</li>
 * </ol>
 *
 * @author Franco Valdebenito
 * @version 2.0
 */
public class JwtFilter implements Filter {

    public static final String API_KEY_HEADER = "X-API-KEY";
    public static final String ROLE_SYSTEM = "ROLE_SYSTEM";

    private static final String LOGIN_PATH = "/auth/login";
    private static final String LOGOUT_PATH = "/auth/logout";
    private static final String HEALTH_PATH = "/health";

    private final String expectedApiKey;

    /**
     * Default no-arg constructor invoked by Apache Tomcat when initializing the filter chain
     * defined in {@code WEB-INF/web.xml}. Reads {@code IOT_API_KEY} from the environment.
     */
    public JwtFilter() {
        this(resolveConfiguredApiKey());
    }

    /**
     * Package-private constructor allowing unit tests to inject a deterministic API key
     * without mutating process environment variables.
     *
     * @param expectedApiKey expected secret value for {@value #API_KEY_HEADER}
     */
    JwtFilter(String expectedApiKey) {
        this.expectedApiKey = expectedApiKey;
    }

    private static String resolveConfiguredApiKey() {
        String envKey = System.getenv("IOT_API_KEY");
        if (envKey == null || envKey.isBlank()) {
            // Development/test fallback - NOT secure for production (change .env)
            return "PEPs_DEV_IOT_API_KEY_CHANGE_ME";
        }
        return envKey;
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;

        String method = req.getMethod();
        String path = extractEffectivePath(req);

        // 1. Preflight OPTIONS requests pass through without credentials
        if ("OPTIONS".equalsIgnoreCase(method)) {
            chain.doFilter(request, response);
            return;
        }

        // 2. Public whitelist (login, logout, health check)
        if (isPublicRoute(path, method)) {
            chain.doFilter(request, response);
            return;
        }

        // 3. Machine-to-Machine X-API-KEY authentication on scoped IoT/ingestion endpoints
        String providedApiKey = req.getHeader(API_KEY_HEADER);
        if (providedApiKey != null && !providedApiKey.isBlank()) {
            if (!isApiKeyAllowedRoute(path, method)) {
                sendUnauthorized(resp, "API key is not authorized for this resource.");
                return;
            }
            if (!isValidApiKey(providedApiKey)) {
                sendUnauthorized(resp, "Invalid API key.");
                return;
            }

            req.setAttribute("authType", "API_KEY");
            req.setAttribute("login", "iot-system");
            req.setAttribute("role", ROLE_SYSTEM);
            chain.doFilter(request, response);
            return;
        }

        // 4. Browser session authentication via HttpOnly JWT cookie (ENF08 & ENF09)
        String token = extractJwtCookie(req);
        Claims claims = JwtUtil.validateToken(token);

        if (claims == null) {
            clearJwtCookie(resp);
            sendUnauthorized(resp, "Session expired or invalid. Please log in again.");
            return;
        }

        req.setAttribute("authType", "JWT");
        req.setAttribute("userId", claims.get("userId", Long.class));
        req.setAttribute("login", claims.getSubject());
        req.setAttribute("role", claims.get("role", String.class));

        chain.doFilter(request, response);
    }

    // -------------------------------------------------------------------------
    // Routing & Authentication Helpers
    // -------------------------------------------------------------------------

    private String extractEffectivePath(HttpServletRequest req) {
        String servletPath = req.getServletPath();
        if (servletPath != null && !servletPath.isBlank()) {
            return servletPath;
        }
        String requestUri = req.getRequestURI();
        if (requestUri == null) {
            return "";
        }
        String contextPath = req.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && requestUri.startsWith(contextPath)) {
            return requestUri.substring(contextPath.length());
        }
        return requestUri;
    }

    private boolean isPublicRoute(String path, String method) {
        if (path == null) {
            return false;
        }
        if ("POST".equalsIgnoreCase(method)
                && (LOGIN_PATH.equals(path) || LOGOUT_PATH.equals(path))) {
            return true;
        }
        return "GET".equalsIgnoreCase(method) && HEALTH_PATH.equals(path);
    }

    /**
     * Defines the subset of endpoints accessible via {@value #API_KEY_HEADER}
     * following the Principle of Least Privilege:
     * <ul>
     *   <li>{@code POST /modules} and {@code POST /modules/{id}/heartbeat}: ESP32 registration &amp; telemetry</li>
     *   <li>{@code POST /interactions}: ESP32 enrichment interaction triggers</li>
     *   <li>{@code POST /observations}: External system &amp; sensor observation ingestion</li>
     *   <li>{@code GET /sounds/{id}/file} and {@code GET /audio/download/...}: Device audio retrieval</li>
     * </ul>
     */
    private boolean isApiKeyAllowedRoute(String path, String method) {
        if (path == null || method == null) {
            return false;
        }
        if ("POST".equalsIgnoreCase(method)) {
            return "/modules".equals(path)
                    || (path.startsWith("/modules/") && path.endsWith("/heartbeat"))
                    || "/interactions".equals(path)
                    || "/observations".equals(path);
        }
        if ("GET".equalsIgnoreCase(method)) {
            return (path.startsWith("/sounds/") && path.endsWith("/file"))
                    || path.startsWith("/audio/download/");
        }
        return false;
    }

    private boolean isValidApiKey(String providedApiKey) {
        if (expectedApiKey == null || expectedApiKey.isBlank()) {
            return false;
        }
        byte[] expectedBytes = expectedApiKey.getBytes(StandardCharsets.UTF_8);
        byte[] providedBytes = providedApiKey.trim().getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expectedBytes, providedBytes);
    }

    private String extractJwtCookie(HttpServletRequest req) {
        Cookie[] cookies = req.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (JwtUtil.COOKIE_NAME.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private void clearJwtCookie(HttpServletResponse resp) {
        resp.addHeader("Set-Cookie",
                JwtUtil.COOKIE_NAME + "=; Path=/; HttpOnly; SameSite=Strict; Max-Age=0");
    }

    private void sendUnauthorized(HttpServletResponse resp, String message) throws IOException {
        resp.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        resp.setContentType("application/json;charset=UTF-8");
        resp.getWriter().write("{\"error\":\"" + message.replace("\"", "'") + "\"}");
    }
}