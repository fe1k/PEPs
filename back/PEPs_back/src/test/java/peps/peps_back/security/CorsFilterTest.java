package peps.peps_back.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link CorsFilter}.
 *
 * @author Franco Valdebenito
 * @version 1.0
 */
@ExtendWith(MockitoExtension.class)
class CorsFilterTest {

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private FilterChain filterChain;

    private CorsFilter corsFilter;

    @BeforeEach
    void setUp() {
        corsFilter = new CorsFilter();
    }

    @Test
    void doFilter_WithAllowedOriginAndGetRequest_ShouldSetCorsHeadersAndContinueChain()
            throws ServletException, IOException {
        when(request.getHeader("Origin")).thenReturn("http://localhost:4200");
        when(request.getMethod()).thenReturn("GET");

        corsFilter.doFilter(request, response, filterChain);

        verify(response).setHeader("Access-Control-Allow-Origin", "http://localhost:4200");
        verify(response).setHeader("Vary", "Origin");
        verify(response).setHeader("Access-Control-Allow-Credentials", "true");
        verify(response).setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, PATCH, DELETE, OPTIONS");
        verify(response).setHeader("Access-Control-Allow-Headers",
                "Content-Type, Authorization, X-Requested-With, X-API-KEY");
        verify(response).setHeader("Access-Control-Max-Age", "3600");
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void doFilter_WithAllowedOriginAndOptionsPreflight_ShouldReturnOkAndShortCircuitChain()
            throws ServletException, IOException {
        when(request.getHeader("Origin")).thenReturn("http://51.75.126.85");
        when(request.getMethod()).thenReturn("OPTIONS");

        corsFilter.doFilter(request, response, filterChain);

        verify(response).setHeader("Access-Control-Allow-Origin", "http://51.75.126.85");
        verify(response).setStatus(HttpServletResponse.SC_OK);
        verify(filterChain, never()).doFilter(request, response);
    }

    @Test
    void doFilter_WithDisallowedOrigin_ShouldNotSetAllowOriginHeaderAndContinueChain()
            throws ServletException, IOException {
        when(request.getHeader("Origin")).thenReturn("http://malicious-site.example");
        when(request.getMethod()).thenReturn("GET");

        corsFilter.doFilter(request, response, filterChain);

        verify(response, never()).setHeader(eq("Access-Control-Allow-Origin"), anyString());
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void doFilter_WithoutOriginHeader_ShouldNotSetCorsHeadersAndContinueChain()
            throws ServletException, IOException {
        when(request.getHeader("Origin")).thenReturn(null);
        when(request.getMethod()).thenReturn("POST");

        corsFilter.doFilter(request, response, filterChain);

        verify(response, never()).setHeader(eq("Access-Control-Allow-Origin"), anyString());
        verify(filterChain).doFilter(request, response);
    }
}