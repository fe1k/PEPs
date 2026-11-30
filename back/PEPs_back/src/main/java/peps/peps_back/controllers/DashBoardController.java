package peps.peps_back.controllers;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import javax.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import peps.peps_back.domain.Interaction;
import peps.peps_back.domain.IoTModule;
import peps.peps_back.domain.Species;
import peps.peps_back.dto.DashboardStatsDTO;
import peps.peps_back.services.InteractionService;
import peps.peps_back.services.IoTModuleService;
import peps.peps_back.services.UserService;

/**
 * REST controller providing aggregated KPI statistics for the main dashboard
 * ({@code /dashboard}) with strict multi-species isolation.
 *
 * @author Franco Valdebenito
 * @version 2.0
 */
@RestController
@RequestMapping("/dashboard")
public class DashBoardController {

    private static final DateTimeFormatter DISPLAY_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final String NO_INTERACTIONS_LABEL = "No interactions";
    private static final int GLOBAL_QUERY_LIMIT = 10000;

    private final InteractionService interactionService;
    private final IoTModuleService ioTModuleService;
    private final UserService userService;

    /**
     * Constructor for dependency injection.
     *
     * @param interactionService service querying interaction telemetry
     * @param ioTModuleService   service querying IoT module statuses
     * @param userService        service resolving supervised species per user
     */
    @Autowired
    public DashBoardController(
            InteractionService interactionService,
            IoTModuleService ioTModuleService,
            UserService userService) {
        this.interactionService = interactionService;
        this.ioTModuleService = ioTModuleService;
        this.userService = userService;
    }

    /**
     * Computes summary dashboard KPIs (total interactions, active modules, latest
     * interaction timestamp) filtered by optional {@code speciesId} and ISO-8601 date range.
     *
     * @param speciesId optional species filter
     * @param startDate optional inclusive start timestamp
     * @param endDate   optional inclusive end timestamp
     * @param request   current HTTP request carrying JWT security attributes
     * @return {@code 200 OK} with {@link DashboardStatsDTO}
     */
    @GetMapping
    public ResponseEntity<DashboardStatsDTO> getDashboardStats(
            @RequestParam(value = "speciesId", required = false) Integer speciesId,
            @RequestParam(value = "startDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(value = "endDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            HttpServletRequest request) {
        AuthenticatedActor actor = requireAuthenticatedUser(request);

        if (startDate != null && endDate != null && endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("endDate must not be earlier than startDate.");
        }

        Set<Integer> targetSpeciesIds = resolveAuthorizedSpeciesScope(actor, speciesId);

        List<Interaction> interactions = fetchScopedInteractions(targetSpeciesIds).stream()
                .filter(i -> isWithinRange(i.getTriggeredAt(), startDate, endDate))
                .toList();

        List<IoTModule> modules = ioTModuleService.getAllModules().stream()
                .filter(m -> targetSpeciesIds == null
                        || (m.getSpecies() != null
                        && targetSpeciesIds.contains(m.getSpecies().getSpeciesId())))
                .toList();

        int totalInteractions = interactions.size();
        int activeModules = (int) modules.stream()
                .filter(m -> Boolean.TRUE.equals(m.getIsActive()))
                .count();

        String lastInteraction = interactions.stream()
                .map(Interaction::getTriggeredAt)
                .filter(ts -> ts != null)
                .max(Comparator.naturalOrder())
                .map(ts -> ts.format(DISPLAY_FORMATTER))
                .orElse(NO_INTERACTIONS_LABEL);

        return ResponseEntity.ok(
                new DashboardStatsDTO(totalInteractions, activeModules, lastInteraction));
    }

    private List<Interaction> fetchScopedInteractions(Set<Integer> targetSpeciesIds) {
        if (targetSpeciesIds == null) {
            return interactionService.getInteractions(0, GLOBAL_QUERY_LIMIT).getContent();
        }
        return targetSpeciesIds.stream()
                .flatMap(id -> interactionService.getInteractionsBySpecies(id).stream())
                .collect(Collectors.toList());
    }

    private boolean isWithinRange(LocalDateTime timestamp, LocalDateTime start, LocalDateTime end) {
        if (timestamp == null) {
            return false;
        }
        if (start != null && timestamp.isBefore(start)) {
            return false;
        }
        return end == null || !timestamp.isAfter(end);
    }

    private Set<Integer> resolveAuthorizedSpeciesScope(
            AuthenticatedActor actor,
            Integer requestedSpeciesId) {
        if (UserService.ROLE_ADMIN.equals(actor.role)) {
            return (requestedSpeciesId != null) ? Set.of(requestedSpeciesId) : null;
        }
        Set<Integer> allowedIds = userService.getUserSpecies(actor.userId).stream()
                .map(Species::getSpeciesId)
                .collect(Collectors.toSet());

        if (requestedSpeciesId != null) {
            if (!allowedIds.contains(requestedSpeciesId)) {
                throw new AccessDeniedException(
                        "Access denied: user is not authorized for species ID " + requestedSpeciesId);
            }
            return Set.of(requestedSpeciesId);
        }
        return allowedIds;
    }

    private AuthenticatedActor requireAuthenticatedUser(HttpServletRequest request) {
        Object userIdAttr = request.getAttribute("userId");
        Object roleAttr = request.getAttribute("role");
        if (!(userIdAttr instanceof Number) || roleAttr == null) {
            throw new InsufficientAuthenticationException("Authentication required to view dashboard.");
        }
        return new AuthenticatedActor(((Number) userIdAttr).intValue(), roleAttr.toString());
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