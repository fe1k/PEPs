package peps.peps_back.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import peps.peps_back.domain.Species;
import peps.peps_back.services.UserService;

import javax.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link SecurityContextHelper}.
 *
 * @author Franco Valdebenito
 * @version 1.0
 */
@ExtendWith(MockitoExtension.class)
class SecurityContextHelperTest {

    @Mock
    private UserService userService;

    @Mock
    private HttpServletRequest request;

    private SecurityContextHelper securityHelper;

    @BeforeEach
    void setUp() {
        securityHelper = new SecurityContextHelper(userService);
    }

    @Test
    void getCurrentUserId_WithLongAttributeFromJwt_ShouldConvertSafelyToInteger() {
        when(request.getAttribute("userId")).thenReturn(15L);

        Integer userId = securityHelper.getCurrentUserId(request);

        assertEquals(15, userId);
    }

    @Test
    void getCurrentUserId_WhenMissingAttribute_ShouldThrowInsufficientAuthenticationException() {
        when(request.getAttribute("userId")).thenReturn(null);

        assertThrows(InsufficientAuthenticationException.class,
                () -> securityHelper.getCurrentUserId(request));
    }

    @Test
    void requireRole_WhenPrincipalHasPermittedRole_ShouldSucceed() {
        when(request.getAttribute("role")).thenReturn(SecurityContextHelper.ROLE_SOIGNEUR);

        assertDoesNotThrow(() -> securityHelper.requireRole(
                request,
                SecurityContextHelper.ROLE_ADMIN,
                SecurityContextHelper.ROLE_SOIGNEUR
        ));
    }

    @Test
    void requireRole_WhenPrincipalLacksPermittedRole_ShouldThrowAccessDeniedException() {
        when(request.getAttribute("role")).thenReturn(SecurityContextHelper.ROLE_CHERCHEUR);

        assertThrows(AccessDeniedException.class, () -> securityHelper.requireRole(
                request,
                SecurityContextHelper.ROLE_ADMIN,
                SecurityContextHelper.ROLE_SOIGNEUR
        ));
    }

    @Test
    void requireSpeciesAccess_WhenAdmin_ShouldBypassSpeciesLookupAndAllow() {
        when(request.getAttribute("role")).thenReturn(SecurityContextHelper.ROLE_ADMIN);

        assertDoesNotThrow(() -> securityHelper.requireSpeciesAccess(request, 99));
        verify(userService, never()).getUserSpecies(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void requireSpeciesAccess_WhenSystemApiKey_ShouldBypassSpeciesLookupAndAllow() {
        when(request.getAttribute("role")).thenReturn(SecurityContextHelper.ROLE_SYSTEM);

        assertDoesNotThrow(() -> securityHelper.requireSpeciesAccess(request, 2));
        verify(userService, never()).getUserSpecies(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void requireSpeciesAccess_WhenKeeperAssignedToSpecies_ShouldAllow() {
        Species aras = new Species();
        aras.setSpeciesId(1);
        aras.setName("Ara");

        when(request.getAttribute("role")).thenReturn(SecurityContextHelper.ROLE_SOIGNEUR);
        when(request.getAttribute("userId")).thenReturn(7L);
        when(userService.getUserSpecies(7)).thenReturn(List.of(aras));

        assertDoesNotThrow(() -> securityHelper.requireSpeciesAccess(request, 1));
    }

    @Test
    void requireSpeciesAccess_WhenResearcherNotAssignedToSpecies_ShouldThrowAccessDeniedException() {
        Species aras = new Species();
        aras.setSpeciesId(1);
        aras.setName("Ara");

        when(request.getAttribute("role")).thenReturn(SecurityContextHelper.ROLE_CHERCHEUR);
        when(request.getAttribute("userId")).thenReturn(8L);
        when(userService.getUserSpecies(8)).thenReturn(List.of(aras));

        assertThrows(AccessDeniedException.class,
                () -> securityHelper.requireSpeciesAccess(request, 2));
    }

    @Test
    void getAccessibleSpeciesIds_WhenSoigneur_ShouldReturnAssignedIdsSet() {
        Species aras = new Species();
        aras.setSpeciesId(1);
        Species dolphins = new Species();
        dolphins.setSpeciesId(2);

        when(request.getAttribute("userId")).thenReturn(7L);
        when(userService.getUserSpecies(7)).thenReturn(List.of(aras, dolphins));

        Set<Integer> accessibleIds = securityHelper.getAccessibleSpeciesIds(request);

        assertEquals(2, accessibleIds.size());
        assertTrue(accessibleIds.containsAll(Set.of(1, 2)));
    }
}