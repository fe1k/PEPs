package peps.peps_back.controllers;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import javax.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import peps.peps_back.domain.Interaction;
import peps.peps_back.domain.IoTModule;
import peps.peps_back.domain.Species;
import peps.peps_back.dto.InteractionDTO;
import peps.peps_back.dto.RecordInteractionRequest;
import peps.peps_back.services.AuditService;
import peps.peps_back.services.InteractionService;
import peps.peps_back.services.IoTModuleService;
import peps.peps_back.services.UserService;

/**
 * REST controller for enclosure {@link Interaction} telemetry ({@code /interactions}),
 * supporting paginated queries with multi-species isolation and real-time
 * event ingestion from ESP32 IoT modules.
 *
 * @author Franco Valdebenito
 * @version 2.0
 */
@RestController
@RequestMapping("/interactions")
public class InteractionController {

    private static final Logger LOGGER = LoggerFactory.getLogger(InteractionController.class);

    private final InteractionService interactionService;
    private final IoTModuleService ioTModuleService;
    private final UserService userService;
    private final AuditService auditService;

    /**
     * Constructor for dependency injection.
     *
     * @param interactionService service handling interaction persistence and IoT triggers
     * @param ioTModuleService   service resolving target modules and species ownership
     * @param userService        service verifying user species permissions
     * @param auditService       service recording manual trigger simulations
     */
    @Autowired
    public InteractionController(
            InteractionService interactionService,
            IoTModuleService ioTModuleService,
            UserService userService,
            AuditService auditService) {
        this.interactionService = interactionService;
        this.ioTModuleService = ioTModuleService;
        this.userService = userService;
        this.auditService = auditService;
    }

    /**
     * Retrieves a paginated list of interactions visible to the authenticated user.
     * {@code ROLE_ADMIN} sees all interactions globally; caretakers and researchers
     * see only interactions belonging to their supervised species.
     *
     * @param page    zero-based page index (defaults to {@code 0})
     * @param size    page size (defaults to {@code 20})
     * @param request current HTTP request carrying JWT security attributes
     * @return {@code 200 OK} with {@link Page} of {@link InteractionDTO}
     */
    @GetMapping
    public ResponseEntity<Page<InteractionDTO>> getInteractions(
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size,
            HttpServletRequest request) {
        AuthenticatedActor actor = requireAuthenticatedUser(request);

        if (UserService.ROLE_ADMIN.equals(actor.role)) {
            Page<InteractionDTO> result = interactionService.getInteractions(page, size)
                    .map(InteractionDTO::fromEntity);
            return ResponseEntity.ok(result);
        }

        if (page < 0 || size <= 0) {
            throw new IllegalArgumentException("Page index must be >= 0 and page size must be > 0.");
        }

        Set<Integer> allowedSpeciesIds = getAllowedSpeciesIds(actor.userId);
        List<InteractionDTO> visible = allowedSpeciesIds.stream()
                .flatMap(speciesId -> interactionService.getInteractionsBySpecies(speciesId).stream())
                .map(InteractionDTO::fromEntity)
                .collect(Collectors.toList());

        int fromIndex = Math.min(page * size, visible.size());
        int toIndex = Math.min(fromIndex + size, visible.size());
        Page<InteractionDTO> paged = new PageImpl<>(
                visible.subList(fromIndex, toIndex),
                PageRequest.of(page, size),
                visible.size()
        );
        return ResponseEntity.ok(paged);
    }

    /**
     * Retrieves all interactions recorded for a specific species after verifying access.
     *
     * @param speciesId target species identifier
     * @param request   current HTTP request carrying JWT security attributes
     * @return {@code 200 OK} with list of {@link InteractionDTO}
     */
    @GetMapping("/species/{speciesId}")
    public ResponseEntity<List<InteractionDTO>> getInteractionsBySpecies(
            @PathVariable("speciesId") Integer speciesId,
            HttpServletRequest request) {
        AuthenticatedActor actor = requireAuthenticatedUser(request);
        verifySpeciesIdAccess(actor, speciesId);

        List<InteractionDTO> results = interactionService.getInteractionsBySpecies(speciesId).stream()
                .map(InteractionDTO::fromEntity)
                .collect(Collectors.toList());
        return ResponseEntity.ok(results);
    }

    /**
     * Retrieves interactions for a specific IoT module within an ISO-8601 time window.
     *
     * @param moduleId target module identifier
     * @param start    inclusive start timestamp
     * @param end      inclusive end timestamp
     * @param request  current HTTP request carrying JWT security attributes
     * @return {@code 200 OK} with list of {@link InteractionDTO}
     */
    @GetMapping("/module/{moduleId}")
    public ResponseEntity<List<InteractionDTO>> getInteractionsByModuleAndPeriod(
            @PathVariable("moduleId") Integer moduleId,
            @RequestParam("start") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @RequestParam("end") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end,
            HttpServletRequest request) {
        AuthenticatedActor actor = requireAuthenticatedUser(request);
        IoTModule module = ioTModuleService.getModuleById(moduleId);
        verifyModuleSpeciesAccess(actor, module);

        List<InteractionDTO> results = interactionService
                .getInteractionsByModuleAndPeriod(moduleId, start, end).stream()
                .map(InteractionDTO::fromEntity)
                .collect(Collectors.toList());
        return ResponseEntity.ok(results);
    }

    /**
     * Records a new interaction event from an IoT device (unauthenticated M2M telemetry)
     * or an authorized web user ({@code ROLE_ADMIN} or {@code ROLE_SOIGNEUR} for that species).
     *
     * @param interactionRequest inbound interaction payload
     * @param request            current HTTP request
     * @return {@code 201 Created} with recorded {@link InteractionDTO}
     */
    @PostMapping
    public ResponseEntity<InteractionDTO> recordInteraction(
            @RequestBody RecordInteractionRequest interactionRequest,
            HttpServletRequest request) {
        if (interactionRequest == null) {
            throw new IllegalArgumentException("Interaction request payload must not be null.");
        }

        AuthenticatedActor actor = extractOptionalActor(request);
        if (actor != null) {
            if (UserService.ROLE_CHERCHEUR.equals(actor.role)) {
                throw new AccessDeniedException(
                        "Access denied: researchers have read-only access to interactions.");
            }
            if (!UserService.ROLE_ADMIN.equals(actor.role)
                    && !UserService.ROLE_SOIGNEUR.equals(actor.role)) {
                throw new AccessDeniedException("Access denied: insufficient privileges.");
            }
            if (interactionRequest.getModuleId() != null) {
                IoTModule module = ioTModuleService.getModuleById(interactionRequest.getModuleId());
                verifyModuleSpeciesAccess(actor, module);
            }
        }

        Interaction recorded = interactionService.processIoTTrigger(
                interactionRequest.getModuleId(),
                interactionRequest.getSoundId(),
                interactionRequest.getInteractionType()
        );

        if (actor != null) {
            auditService.logEntityAction(
                    actor.userId,
                    "RECORD_INTERACTION",
                    "Interaction",
                    recorded.getInteractionId(),
                    "Recorded interaction '" + recorded.getInteractionType()
                            + "' for module ID " + interactionRequest.getModuleId()
            );
            LOGGER.info("User {} manually recorded interaction {} on module {}",
                    actor.userId, recorded.getInteractionId(), interactionRequest.getModuleId());
        } else {
            LOGGER.debug("IoT module {} recorded interaction {} ('{}')",
                    interactionRequest.getModuleId(),
                    recorded.getInteractionId(),
                    recorded.getInteractionType());
        }

        return ResponseEntity.status(HttpStatus.CREATED).body(InteractionDTO.fromEntity(recorded));
    }

    private AuthenticatedActor requireAuthenticatedUser(HttpServletRequest request) {
        AuthenticatedActor actor = extractOptionalActor(request);
        if (actor == null) {
            throw new InsufficientAuthenticationException("Authentication required to view interactions.");
        }
        return actor;
    }

    private AuthenticatedActor extractOptionalActor(HttpServletRequest request) {
        Object userIdAttr = request.getAttribute("userId");
        Object roleAttr = request.getAttribute("role");
        if (userIdAttr instanceof Number && roleAttr != null) {
            return new AuthenticatedActor(((Number) userIdAttr).intValue(), roleAttr.toString());
        }
        return null;
    }

    private Set<Integer> getAllowedSpeciesIds(Integer userId) {
        return userService.getUserSpecies(userId).stream()
                .map(Species::getSpeciesId)
                .collect(Collectors.toSet());
    }

    private void verifySpeciesIdAccess(AuthenticatedActor actor, Integer speciesId) {
        if (UserService.ROLE_ADMIN.equals(actor.role)) {
            return;
        }
        if (speciesId == null || !getAllowedSpeciesIds(actor.userId).contains(speciesId)) {
            throw new AccessDeniedException(
                    "Access denied: user is not authorized for species ID " + speciesId);
        }
    }

    private void verifyModuleSpeciesAccess(AuthenticatedActor actor, IoTModule module) {
        Integer speciesId = (module.getSpecies() != null)
                ? module.getSpecies().getSpeciesId()
                : null;
        verifySpeciesIdAccess(actor, speciesId);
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