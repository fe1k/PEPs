package peps.peps_back.controllers;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import javax.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import peps.peps_back.domain.IoTModule;
import peps.peps_back.domain.Species;
import peps.peps_back.dto.IoTModuleDTO;
import peps.peps_back.dto.UpdateModuleConfigRequest;
import peps.peps_back.services.AuditService;
import peps.peps_back.services.IoTModuleService;
import peps.peps_back.services.UserService;

/**
 * REST controller for IoT enclosure modules ({@code /modules}).
 * Enforces RBAC role permissions and multi-species data isolation
 * for web users, while exposing a heartbeat synchronization endpoint for ESP32 devices.
 *
 * @author Franco Valdebenito
 * @version 1.0
 */
@RestController
@RequestMapping("/modules")
public class IoTModuleController {

    private static final Logger LOGGER = LoggerFactory.getLogger(IoTModuleController.class);

    private final IoTModuleService ioTModuleService;
    private final UserService userService;
    private final AuditService auditService;

    /**
     * Constructor for dependency injection.
     *
     * @param ioTModuleService service handling IoT module lifecycle and configuration
     * @param userService      service resolving supervised species per user
     * @param auditService     service recording configuration changes
     */
    @Autowired
    public IoTModuleController(
            IoTModuleService ioTModuleService,
            UserService userService,
            AuditService auditService) {
        this.ioTModuleService = ioTModuleService;
        this.userService = userService;
        this.auditService = auditService;
    }

    /**
     * Lists IoT modules visible to the authenticated user, optionally filtered by species.
     * {@code ROLE_ADMIN} sees all modules; caretakers and researchers see only modules
     * belonging to their supervised species.
     *
     * @param speciesId optional species filter
     * @param request   current HTTP request carrying JWT security attributes
     * @return {@code 200 OK} with list of {@link IoTModuleDTO}
     */
    @GetMapping
    public ResponseEntity<List<IoTModuleDTO>> getAllModules(
            @RequestParam(value = "speciesId", required = false) Integer speciesId,
            HttpServletRequest request) {
        AuthenticatedActor actor = requireAuthenticatedUser(request);
        List<IoTModule> allModules = ioTModuleService.getAllModules();

        if (UserService.ROLE_ADMIN.equals(actor.role)) {
            List<IoTModuleDTO> result = allModules.stream()
                    .filter(m -> speciesId == null || matchesSpecies(m, speciesId))
                    .map(IoTModuleDTO::fromEntity)
                    .collect(Collectors.toList());
            return ResponseEntity.ok(result);
        }

        Set<Integer> allowedSpeciesIds = getAllowedSpeciesIds(actor.userId);
        if (speciesId != null && !allowedSpeciesIds.contains(speciesId)) {
            throw new AccessDeniedException(
                    "Access denied: user is not authorized for species ID " + speciesId);
        }

        List<IoTModuleDTO> filtered = allModules.stream()
                .filter(m -> m.getSpecies() != null
                        && allowedSpeciesIds.contains(m.getSpecies().getSpeciesId()))
                .filter(m -> speciesId == null || matchesSpecies(m, speciesId))
                .map(IoTModuleDTO::fromEntity)
                .collect(Collectors.toList());

        return ResponseEntity.ok(filtered);
    }

    /**
     * Retrieves a single IoT module by its primary key after verifying species access.
     *
     * @param id      target module ID
     * @param request current HTTP request carrying JWT security attributes
     * @return {@code 200 OK} with {@link IoTModuleDTO}
     */
    @GetMapping("/{id}")
    public ResponseEntity<IoTModuleDTO> getModuleById(
            @PathVariable("id") Integer id,
            HttpServletRequest request) {
        AuthenticatedActor actor = requireAuthenticatedUser(request);
        IoTModule module = ioTModuleService.getModuleById(id);
        verifySpeciesAccess(actor, module);

        return ResponseEntity.ok(IoTModuleDTO.fromEntity(module));
    }

    /**
     * Updates runtime configuration (volume and operating mode) for an IoT module.
     * Restricted to {@code ROLE_ADMIN} and {@code ROLE_SOIGNEUR} authorized for the module's species.
     *
     * @param id            target module ID
     * @param configRequest inbound configuration payload
     * @param request       current HTTP request carrying JWT security attributes
     * @return {@code 200 OK} with updated {@link IoTModuleDTO}
     */
    @PutMapping("/{id}/config")
    public ResponseEntity<IoTModuleDTO> updateConfiguration(
            @PathVariable("id") Integer id,
            @RequestBody UpdateModuleConfigRequest configRequest,
            HttpServletRequest request) {
        AuthenticatedActor actor = requireAuthenticatedUser(request);

        if (UserService.ROLE_CHERCHEUR.equals(actor.role)) {
            throw new AccessDeniedException(
                    "Access denied: researchers have read-only access to IoT modules.");
        }
        if (!UserService.ROLE_ADMIN.equals(actor.role)
                && !UserService.ROLE_SOIGNEUR.equals(actor.role)) {
            throw new AccessDeniedException("Access denied: insufficient privileges to configure modules.");
        }
        if (configRequest == null) {
            throw new IllegalArgumentException("Module configuration payload must not be null.");
        }

        IoTModule existing = ioTModuleService.getModuleById(id);
        verifySpeciesAccess(actor, existing);

        IoTModule updated = ioTModuleService.updateModuleConfig(
                id,
                configRequest.getVolume(),
                configRequest.getCurrentMode()
        );

        auditService.logEntityAction(
                actor.userId,
                "UPDATE_CONFIG",
                "IoTModule",
                updated.getModuleId(),
                "Updated module '" + updated.getName() + "' configuration (volume="
                        + updated.getVolume() + ", currentMode=" + updated.getCurrentMode() + ")"
        );

        LOGGER.info("User {} updated configuration for IoT module {} ('{}')",
                actor.userId, updated.getModuleId(), updated.getName());
        return ResponseEntity.ok(IoTModuleDTO.fromEntity(updated));
    }

    /**
     * Records a keep-alive heartbeat from an ESP32 module (or simulator) and returns
     * the module's current desired configuration (Digital Twin sync).
     *
     * @param id target module ID
     * @return {@code 200 OK} with synchronized {@link IoTModuleDTO}
     */
    @PostMapping("/{id}/heartbeat")
    public ResponseEntity<IoTModuleDTO> registerHeartbeat(@PathVariable("id") Integer id) {
        ioTModuleService.registerHeartbeat(id);
        IoTModule module = ioTModuleService.getModuleById(id);
        LOGGER.debug("Heartbeat processed for IoT module ID {}", id);
        return ResponseEntity.ok(IoTModuleDTO.fromEntity(module));
    }

    private AuthenticatedActor requireAuthenticatedUser(HttpServletRequest request) {
        Object userIdAttr = request.getAttribute("userId");
        Object roleAttr = request.getAttribute("role");
        if (!(userIdAttr instanceof Number) || roleAttr == null) {
            throw new InsufficientAuthenticationException("Authentication required to access IoT modules.");
        }
        return new AuthenticatedActor(((Number) userIdAttr).intValue(), roleAttr.toString());
    }

    private Set<Integer> getAllowedSpeciesIds(Integer userId) {
        return userService.getUserSpecies(userId).stream()
                .map(Species::getSpeciesId)
                .collect(Collectors.toSet());
    }

    private void verifySpeciesAccess(AuthenticatedActor actor, IoTModule module) {
        if (UserService.ROLE_ADMIN.equals(actor.role)) {
            return;
        }
        Integer moduleSpeciesId = (module.getSpecies() != null)
                ? module.getSpecies().getSpeciesId()
                : null;
        Set<Integer> allowedSpeciesIds = getAllowedSpeciesIds(actor.userId);
        if (moduleSpeciesId == null || !allowedSpeciesIds.contains(moduleSpeciesId)) {
            throw new AccessDeniedException(
                    "Access denied: user is not authorized to access module ID " + module.getModuleId());
        }
    }

    private boolean matchesSpecies(IoTModule module, Integer speciesId) {
        return module.getSpecies() != null && speciesId.equals(module.getSpecies().getSpeciesId());
    }

    private static final class AuthenticatedActor {
        private final Integer userId;
        private final String role;

        private AuthenticatedActor(Integer userId, String role) {
            this.userId = userId;
            this.role = role;
        }
    }
}