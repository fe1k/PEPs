package peps.peps_back.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.stereotype.Component;
import peps.peps_back.domain.Species;
import peps.peps_back.services.UserService;

import javax.servlet.http.HttpServletRequest;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Helper component used by REST controllers to extract authenticated principal attributes
 * attached by {@link JwtFilter} and enforce Role-Based Access Control (RBAC) as well as
 * multi-species data isolation.
 *
 * @author Franco Valdebenito
 * @version 1.0
 */
@Component
public class SecurityContextHelper {

    public static final String ROLE_ADMIN = "ROLE_ADMIN";
    public static final String ROLE_SOIGNEUR = "ROLE_SOIGNEUR";
    public static final String ROLE_CHERCHEUR = "ROLE_CHERCHEUR";
    public static final String ROLE_SYSTEM = JwtFilter.ROLE_SYSTEM;

    private final UserService userService;

    public SecurityContextHelper(UserService userService) {
        this.userService = userService;
    }

    /**
     * Extracts the authenticated user's database primary key from the HTTP request.
     * Safely converts {@link Number} attributes ({@link Long} from JWT claims or {@link Integer})
     * into {@link Integer} to match JPA entity identifiers.
     *
     * @param request current HTTP request populated by {@link JwtFilter}
     * @return authenticated user ID
     * @throws InsufficientAuthenticationException if no valid user ID is present on the request
     */
    public Integer getCurrentUserId(HttpServletRequest request) {
        if (request == null) {
            throw new InsufficientAuthenticationException("Authentication required: missing HTTP request.");
        }
        Object rawUserId = request.getAttribute("userId");
        if (rawUserId instanceof Number number) {
            return number.intValue();
        }
        throw new InsufficientAuthenticationException("Authentication required: missing user identifier.");
    }

    /**
     * Extracts the authenticated principal login name from the HTTP request.
     *
     * @param request current HTTP request populated by {@link JwtFilter}
     * @return authenticated login string
     * @throws InsufficientAuthenticationException if login attribute is absent
     */
    public String getCurrentLogin(HttpServletRequest request) {
        if (request == null) {
            throw new InsufficientAuthenticationException("Authentication required: missing HTTP request.");
        }
        Object login = request.getAttribute("login");
        if (login instanceof String loginStr && !loginStr.isBlank()) {
            return loginStr;
        }
        throw new InsufficientAuthenticationException("Authentication required: missing principal login.");
    }

    /**
     * Extracts the authenticated principal RBAC role from the HTTP request.
     *
     * @param request current HTTP request populated by {@link JwtFilter}
     * @return role string (e.g., {@code ROLE_ADMIN}, {@code ROLE_SOIGNEUR}, {@code ROLE_CHERCHEUR}, {@code ROLE_SYSTEM})
     * @throws InsufficientAuthenticationException if role attribute is absent
     */
    public String getCurrentRole(HttpServletRequest request) {
        if (request == null) {
            throw new InsufficientAuthenticationException("Authentication required: missing HTTP request.");
        }
        Object role = request.getAttribute("role");
        if (role instanceof String roleStr && !roleStr.isBlank()) {
            return roleStr;
        }
        throw new InsufficientAuthenticationException("Authentication required: missing principal role.");
    }

    /**
     * Checks whether the current principal holds global administrator privileges.
     *
     * @param request current HTTP request
     * @return {@code true} if role is {@value #ROLE_ADMIN}
     */
    public boolean isAdmin(HttpServletRequest request) {
        return ROLE_ADMIN.equals(getCurrentRole(request));
    }

    /**
     * Checks whether the current request was authenticated via machine-to-machine {@code X-API-KEY}.
     *
     * @param request current HTTP request
     * @return {@code true} if role is {@value #ROLE_SYSTEM}
     */
    public boolean isSystem(HttpServletRequest request) {
        return ROLE_SYSTEM.equals(getCurrentRole(request));
    }

    /**
     * Enforces that the authenticated principal holds at least one of the specified roles.
     *
     * @param request      current HTTP request
     * @param allowedRoles permitted roles for the endpoint
     * @throws AccessDeniedException if the principal's role is not in {@code allowedRoles}
     */
    public void requireRole(HttpServletRequest request, String... allowedRoles) {
        String currentRole = getCurrentRole(request);
        boolean authorized = Arrays.asList(allowedRoles).contains(currentRole);
        if (!authorized) {
            throw new AccessDeniedException(
                    "Access denied: role '" + currentRole + "' is not authorized for this operation.");
        }
    }

    /**
     * Enforces multi-species data isolation and prevents cross-species
     * Insecure Direct Object Reference (IDOR) attacks.
     * {@value #ROLE_ADMIN} and {@value #ROLE_SYSTEM} principals have global access;
     * {@value #ROLE_SOIGNEUR} and {@value #ROLE_CHERCHEUR} principals may only access species
     * explicitly assigned in their {@code supervisedSpecies} set.
     *
     * @param request   current HTTP request
     * @param speciesId target species identifier
     * @throws IllegalArgumentException if {@code speciesId} is {@code null}
     * @throws AccessDeniedException    if the user is not assigned to {@code speciesId}
     */
    public void requireSpeciesAccess(HttpServletRequest request, Integer speciesId) {
        if (speciesId == null) {
            throw new IllegalArgumentException("Species ID must not be null.");
        }

        String role = getCurrentRole(request);
        if (ROLE_ADMIN.equals(role) || ROLE_SYSTEM.equals(role)) {
            return;
        }

        Integer userId = getCurrentUserId(request);
        List<Species> supervisedSpecies = userService.getUserSpecies(userId);
        boolean hasAccess = supervisedSpecies.stream()
                .anyMatch(species -> speciesId.equals(species.getSpeciesId()));

        if (!hasAccess) {
            throw new AccessDeniedException(
                    "Access denied: user is not assigned to species ID " + speciesId + ".");
        }
    }

    /**
     * Returns the set of species IDs accessible to the current user.
     * Useful when filtering collection endpoints for keepers and researchers.
     *
     * @param request current HTTP request
     * @return set of authorized species IDs
     */
    public Set<Integer> getAccessibleSpeciesIds(HttpServletRequest request) {
        Integer userId = getCurrentUserId(request);
        return userService.getUserSpecies(userId).stream()
                .map(Species::getSpeciesId)
                .collect(Collectors.toSet());
    }
}