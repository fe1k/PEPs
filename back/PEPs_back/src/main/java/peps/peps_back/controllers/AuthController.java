package peps.peps_back.controllers;

import io.jsonwebtoken.Claims;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import peps.peps_back.domain.User;
import peps.peps_back.dto.AuthRequest;
import peps.peps_back.dto.AuthResponseDTO;
import peps.peps_back.dto.SpeciesDTO;
import peps.peps_back.security.JwtUtil;
import peps.peps_back.security.SecurityContextHelper;
import peps.peps_back.services.AuditService;
import peps.peps_back.services.UserService;

import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * REST controller handling user authentication, session cookie lifecycle (30-minute TTL),
 * and active principal profile resolution ({@code GET /auth/me}).
 *
 * @author Franco Valdebenito
 * @version 2.0
 */
@RestController
@RequestMapping("/auth")
public class AuthController {

    private static final Logger LOGGER = LoggerFactory.getLogger(AuthController.class);
    private static final long SESSION_COOKIE_MAX_AGE_SECONDS = 30L * 60L; // 30 minutes

    private final UserService userService;
    private final AuditService auditService;
    private final SecurityContextHelper securityHelper;

    @Autowired
    public AuthController(
            UserService userService,
            AuditService auditService,
            SecurityContextHelper securityHelper) {
        this.userService = userService;
        this.auditService = auditService;
        this.securityHelper = securityHelper;
    }

    /**
     * Authenticates a user with login and password, issues an {@code HttpOnly} JWT session cookie
     * valid for 30 minutes, logs the login event,and returns the user's profile and
     * authorized species list.
     *
     * @param request  credentials payload ({@code login}, {@code password})
     * @param response HTTP servlet response used to attach the {@code Set-Cookie} header
     * @return {@code 200 OK} with {@link AuthResponseDTO}
     */
    @PostMapping("/login")
    public ResponseEntity<AuthResponseDTO> login(
            @RequestBody(required = false) AuthRequest request,
            HttpServletResponse response) {

        if (request == null) {
            throw new IllegalArgumentException("Authentication request body must not be null.");
        }

        String token = userService.authenticate(request.getLogin(), request.getPassword());
        User user = userService.getUserByLogin(request.getLogin());
        List<SpeciesDTO> speciesDtos = resolveUserSpeciesDtos(user.getUserId());

        ResponseCookie jwtCookie = ResponseCookie.from(JwtUtil.COOKIE_NAME, token)
                .httpOnly(true)
                .path("/")
                .sameSite("Strict")
                .maxAge(SESSION_COOKIE_MAX_AGE_SECONDS)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, jwtCookie.toString());

        auditService.logAction(
                user.getUserId(),
                "LOGIN",
                "User '" + user.getLogin() + "' authenticated successfully."
        );

        AuthResponseDTO body = new AuthResponseDTO(
                true,
                user.getUserId(),
                user.getLogin(),
                user.getRole(),
                speciesDtos,
                "Authentication successful."
        );
        return ResponseEntity.ok(body);
    }

    /**
     * Terminates the current user session by overwriting the {@code HttpOnly} JWT cookie
     * with {@code Max-Age=0} and recording a logout audit entry if a valid session existed.
     *
     * @param request  HTTP servlet request
     * @param response HTTP servlet response
     * @return {@code 200 OK} confirmation message
     */
    @PostMapping("/logout")
    public ResponseEntity<Map<String, String>> logout(
            HttpServletRequest request,
            HttpServletResponse response) {

        recordLogoutIfSessionActive(request);

        ResponseCookie expiredCookie = ResponseCookie.from(JwtUtil.COOKIE_NAME, "")
                .httpOnly(true)
                .path("/")
                .sameSite("Strict")
                .maxAge(0)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, expiredCookie.toString());

        return ResponseEntity.ok(Map.of("message", "Logged out successfully."));
    }

    /**
     * Returns the currently authenticated user's identity, role, and authorized species.
     *
     * @param request HTTP servlet request populated by {@code JwtFilter}
     * @return {@code 200 OK} with {@link AuthResponseDTO}
     */
    @GetMapping("/me")
    public ResponseEntity<AuthResponseDTO> getCurrentUser(HttpServletRequest request) {
        String login = securityHelper.getCurrentLogin(request);
        User user = userService.getUserByLogin(login);

        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new BadCredentialsException("User account is disabled.");
        }

        List<SpeciesDTO> speciesDtos = resolveUserSpeciesDtos(user.getUserId());

        AuthResponseDTO body = new AuthResponseDTO(
                true,
                user.getUserId(),
                user.getLogin(),
                user.getRole(),
                speciesDtos,
                "Active session."
        );
        return ResponseEntity.ok(body);
    }

    private List<SpeciesDTO> resolveUserSpeciesDtos(Integer userId) {
        return userService.getUserSpecies(userId).stream()
                .map(SpeciesDTO::fromEntity)
                .collect(Collectors.toList());
    }

    private void recordLogoutIfSessionActive(HttpServletRequest request) {
        try {
            Object rawUserId = request.getAttribute("userId");
            if (rawUserId instanceof Number number) {
                auditService.logAction(number.intValue(), "LOGOUT", "User logged out.");
                return;
            }
            Cookie[] cookies = request.getCookies();
            if (cookies == null) {
                return;
            }
            for (Cookie cookie : cookies) {
                if (JwtUtil.COOKIE_NAME.equals(cookie.getName())) {
                    Claims claims = JwtUtil.validateToken(cookie.getValue());
                    if (claims != null && claims.get("userId", Long.class) != null) {
                        Integer userId = claims.get("userId", Long.class).intValue();
                        auditService.logAction(userId, "LOGOUT", "User logged out.");
                    }
                    break;
                }
            }
        } catch (Exception ex) {
            LOGGER.debug("Skipping logout audit log: {}", ex.getMessage());
        }
    }
}