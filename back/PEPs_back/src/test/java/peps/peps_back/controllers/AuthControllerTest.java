package peps.peps_back.controllers;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import peps.peps_back.domain.Species;
import peps.peps_back.domain.User;
import peps.peps_back.dto.AuthRequest;
import peps.peps_back.security.JwtUtil;
import peps.peps_back.security.SecurityContextHelper;
import peps.peps_back.services.AuditService;
import peps.peps_back.services.UserService;

import javax.servlet.http.Cookie;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Unit tests for {@link AuthController}.
 *
 * @author Franco Valdebenito
 * @version 1.0
 */
@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private UserService userService;

    @Mock
    private AuditService auditService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        SecurityContextHelper securityHelper = new SecurityContextHelper(userService);
        AuthController authController = new AuthController(userService, auditService, securityHelper);

        mockMvc = MockMvcBuilders.standaloneSetup(authController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        objectMapper = new ObjectMapper();
    }

    @Test
    void login_WithValidCredentials_ShouldReturn200AndSetHttpOnlyCookie() throws Exception {
        User keeper = new User();
        keeper.setUserId(4);
        keeper.setLogin("soigneur_ara");
        keeper.setRole("ROLE_SOIGNEUR");
        keeper.setIsActive(true);

        Species macaws = new Species();
        macaws.setSpeciesId(1);
        macaws.setName("Macaws");
        macaws.setDescription("Blue-and-yellow macaws");

        when(userService.authenticate("soigneur_ara", "secret123")).thenReturn("mock.jwt.token");
        when(userService.getUserByLogin("soigneur_ara")).thenReturn(keeper);
        when(userService.getUserSpecies(4)).thenReturn(List.of(macaws));

        AuthRequest request = new AuthRequest("soigneur_ara", "secret123");

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("jwt=mock.jwt.token")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("HttpOnly")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("SameSite=Strict")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=1800")))
                .andExpect(jsonPath("$.authenticated", is(true)))
                .andExpect(jsonPath("$.userId", is(4)))
                .andExpect(jsonPath("$.login", is("soigneur_ara")))
                .andExpect(jsonPath("$.role", is("ROLE_SOIGNEUR")))
                .andExpect(jsonPath("$.supervisedSpecies", hasSize(1)))
                .andExpect(jsonPath("$.supervisedSpecies[0].name", is("Macaws")));

        verify(auditService).logAction(eq(4), eq("LOGIN"), contains("soigneur_ara"));
    }

    @Test
    void login_WithInvalidCredentials_ShouldReturn401Unauthorized() throws Exception {
        when(userService.authenticate("soigneur_ara", "wrong"))
                .thenThrow(new BadCredentialsException("Invalid credentials or inactive user account"));

        AuthRequest request = new AuthRequest("soigneur_ara", "wrong");

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.message", is("Invalid credentials or inactive user account")));
    }

    @Test
    void login_WithBlankFields_ShouldReturn400BadRequest() throws Exception {
        when(userService.authenticate("", ""))
                .thenThrow(new IllegalArgumentException("Login must not be null or blank"));

        AuthRequest request = new AuthRequest("", "");

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", is("Login must not be null or blank")));
    }

    @Test
    void logout_WithActiveJwtCookie_ShouldClearCookieAndRecordAudit() throws Exception {
        String validToken = JwtUtil.generateToken(4L, "soigneur_ara", "ROLE_SOIGNEUR");

        mockMvc.perform(post("/auth/logout")
                        .cookie(new Cookie(JwtUtil.COOKIE_NAME, validToken)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("jwt=")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")))
                .andExpect(jsonPath("$.message", is("Logged out successfully.")));

        verify(auditService).logAction(eq(4), eq("LOGOUT"), contains("logged out"));
    }

    @Test
    void me_WhenAuthenticated_ShouldReturnUserProfileAndSpecies() throws Exception {
        User admin = new User();
        admin.setUserId(1);
        admin.setLogin("admin");
        admin.setRole("ROLE_ADMIN");
        admin.setIsActive(true);

        Species macaws = new Species();
        macaws.setSpeciesId(1);
        macaws.setName("Macaws");

        Species dolphins = new Species();
        dolphins.setSpeciesId(2);
        dolphins.setName("Dolphins");

        when(userService.getUserByLogin("admin")).thenReturn(admin);
        when(userService.getUserSpecies(1)).thenReturn(List.of(macaws, dolphins));

        mockMvc.perform(get("/auth/me")
                        .requestAttr("userId", 1L)
                        .requestAttr("login", "admin")
                        .requestAttr("role", "ROLE_ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated", is(true)))
                .andExpect(jsonPath("$.login", is("admin")))
                .andExpect(jsonPath("$.role", is("ROLE_ADMIN")))
                .andExpect(jsonPath("$.supervisedSpecies", hasSize(2)));
    }

    @Test
    void me_WhenUnauthenticated_ShouldReturn401Unauthorized() throws Exception {
        mockMvc.perform(get("/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));
    }
}