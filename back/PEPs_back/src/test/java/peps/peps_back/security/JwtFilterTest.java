package peps.peps_back.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link JwtFilter}.
 *
 * @author Franco Valdebenito
 * @version 1.1
 */
@ExtendWith(MockitoExtension.class)
class JwtFilterTest {

    private static final String TEST_API_KEY = "test-iot-secret-key-2026";

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private FilterChain filterChain;

    private StringWriter responseBodyWriter;
    private JwtFilter jwtFilter;

    @BeforeEach
    void setUp() throws IOException {
        jwtFilter = new JwtFilter(TEST_API_KEY);
        responseBodyWriter = new StringWriter();
        lenient().when(response.getWriter()).thenReturn(new PrintWriter(responseBodyWriter));
    }

    @Test
    void doFilter_WithPublicLoginRoute_ShouldBypassAuthAndContinueChain()
            throws ServletException, IOException {
        when(request.getMethod()).thenReturn("POST");
        when(request.getServletPath()).thenReturn("/auth/login");

        jwtFilter.doFilter(request, response, filterChain);

        verify(filterChain).doFilter(request, response);
        verify(response, never()).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
    }

    @Test
    void doFilter_WithPublicHealthRoute_ShouldBypassAuthAndContinueChain()
            throws ServletException, IOException {
        when(request.getMethod()).thenReturn("GET");
        when(request.getServletPath()).thenReturn("/health");

        jwtFilter.doFilter(request, response, filterChain);

        verify(filterChain).doFilter(request, response);
        verify(response, never()).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
    }

    @Test
    void doFilter_WithValidJwtCookie_ShouldAttachIdentityAttributesWithoutPermissionAndContinue()
            throws ServletException, IOException {
        String validJwt = JwtUtil.generateToken(42L, "soigneur_dauphin", "ROLE_SOIGNEUR");
        when(request.getMethod()).thenReturn("GET");
        when(request.getServletPath()).thenReturn("/modules");
        when(request.getCookies()).thenReturn(new Cookie[]{new Cookie(JwtUtil.COOKIE_NAME, validJwt)});

        jwtFilter.doFilter(request, response, filterChain);

        verify(request).setAttribute("authType", "JWT");
        verify(request).setAttribute("userId", 42L);
        verify(request).setAttribute("login", "soigneur_dauphin");
        verify(request).setAttribute("role", "ROLE_SOIGNEUR");
        verify(request, never()).setAttribute(eq("permission"), anyString());
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void doFilter_WithExpiredOrMissingJwtOnProtectedRoute_ShouldClearCookieAndReturn401()
            throws ServletException, IOException {
        String expiredJwt = JwtUtil.generateExpiredToken("admin");
        when(request.getMethod()).thenReturn("GET");
        when(request.getServletPath()).thenReturn("/users");
        when(request.getCookies()).thenReturn(new Cookie[]{new Cookie(JwtUtil.COOKIE_NAME, expiredJwt)});

        jwtFilter.doFilter(request, response, filterChain);

        verify(response).addHeader(eq("Set-Cookie"), contains("Max-Age=0"));
        verify(response).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        verify(filterChain, never()).doFilter(request, response);
        assertTrue(responseBodyWriter.toString().contains("Session expired or invalid"));
    }

    @Test
    void doFilter_WithUnauthenticatedPostToInteractions_ShouldRejectWith401_ENF10()
            throws ServletException, IOException {
        when(request.getMethod()).thenReturn("POST");
        when(request.getServletPath()).thenReturn("/interactions");
        when(request.getHeader(JwtFilter.API_KEY_HEADER)).thenReturn(null);
        when(request.getCookies()).thenReturn(null);

        jwtFilter.doFilter(request, response, filterChain);

        verify(response).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        verify(filterChain, never()).doFilter(request, response);
    }

    @Test
    void doFilter_WithValidApiKeyOnExternalMeasurementIngestion_ShouldAuthenticateAsSystem_ENF10()
            throws ServletException, IOException {
        when(request.getMethod()).thenReturn("POST");
        when(request.getServletPath()).thenReturn("/measurements");
        when(request.getHeader(JwtFilter.API_KEY_HEADER)).thenReturn(TEST_API_KEY);

        jwtFilter.doFilter(request, response, filterChain);

        verify(request).setAttribute("authType", "API_KEY");
        verify(request).setAttribute("login", "iot-system");
        verify(request).setAttribute("role", JwtFilter.ROLE_SYSTEM);
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void doFilter_WithValidApiKeyOnModuleHeartbeat_ShouldAuthenticateAsSystem_ENF10()
            throws ServletException, IOException {
        when(request.getMethod()).thenReturn("POST");
        when(request.getServletPath()).thenReturn("/modules/101/heartbeat");
        when(request.getHeader(JwtFilter.API_KEY_HEADER)).thenReturn(TEST_API_KEY);

        jwtFilter.doFilter(request, response, filterChain);

        verify(request).setAttribute("authType", "API_KEY");
        verify(request).setAttribute("login", "iot-system");
        verify(request).setAttribute("role", JwtFilter.ROLE_SYSTEM);
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void doFilter_WithValidApiKeyOnAudioDownloadTrigger_ShouldAuthenticateAsSystem_ENF10()
            throws ServletException, IOException {
        when(request.getMethod()).thenReturn("POST");
        when(request.getServletPath()).thenReturn("/audio/download/10");
        when(request.getHeader(JwtFilter.API_KEY_HEADER)).thenReturn(TEST_API_KEY);

        jwtFilter.doFilter(request, response, filterChain);

        verify(request).setAttribute("authType", "API_KEY");
        verify(request).setAttribute("login", "iot-system");
        verify(request).setAttribute("role", JwtFilter.ROLE_SYSTEM);
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void doFilter_WithInvalidApiKey_ShouldRejectWith401()
            throws ServletException, IOException {
        when(request.getMethod()).thenReturn("POST");
        when(request.getServletPath()).thenReturn("/modules/101/heartbeat");
        when(request.getHeader(JwtFilter.API_KEY_HEADER)).thenReturn("forged-wrong-key");

        jwtFilter.doFilter(request, response, filterChain);

        verify(response).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        verify(filterChain, never()).doFilter(request, response);
        assertTrue(responseBodyWriter.toString().contains("Invalid API key"));
    }

    @Test
    void doFilter_WithValidApiKeyOnAdminUsersRoute_ShouldEnforceLeastPrivilegeAndReturn401()
            throws ServletException, IOException {
        when(request.getMethod()).thenReturn("GET");
        when(request.getServletPath()).thenReturn("/users");
        when(request.getHeader(JwtFilter.API_KEY_HEADER)).thenReturn(TEST_API_KEY);

        jwtFilter.doFilter(request, response, filterChain);

        verify(response).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        verify(filterChain, never()).doFilter(request, response);
    }

    @Test
    void doFilter_WithValidKeeperJwtOnManualMeasurementPost_ShouldAllowHumanAccess()
            throws ServletException, IOException {
        String keeperJwt = JwtUtil.generateToken(10L, "soigneur_ara", "ROLE_SOIGNEUR");
        when(request.getMethod()).thenReturn("POST");
        when(request.getServletPath()).thenReturn("/measurements");
        when(request.getHeader(JwtFilter.API_KEY_HEADER)).thenReturn(null);
        when(request.getCookies()).thenReturn(new Cookie[]{new Cookie(JwtUtil.COOKIE_NAME, keeperJwt)});

        jwtFilter.doFilter(request, response, filterChain);

        verify(request).setAttribute("authType", "JWT");
        verify(request).setAttribute("userId", 10L);
        verify(request).setAttribute("role", "ROLE_SOIGNEUR");
        verify(filterChain).doFilter(request, response);
    }
}