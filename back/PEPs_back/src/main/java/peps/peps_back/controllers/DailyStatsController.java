package peps.peps_back.controllers;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
import peps.peps_back.domain.Species;
import peps.peps_back.dto.DailyDataDTO;
import peps.peps_back.services.InteractionService;
import peps.peps_back.services.UserService;

/**
 * REST controller providing hourly and daily interaction histograms
 * ({@code /daily-stats}) with multi-species isolation.
 *
 * @author Franco Valdebenito
 * @version 2.0
 */
@RestController
@RequestMapping("/daily-stats")
public class DailyStatsController {

    private static final DateTimeFormatter DAY_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final int START_HOUR = 8;
    private static final int END_HOUR = 20;
    private static final int GLOBAL_QUERY_LIMIT = 10000;

    private final InteractionService interactionService;
    private final UserService userService;

    /**
     * Constructor for dependency injection.
     *
     * @param interactionService service querying enclosure interactions
     * @param userService        service resolving supervised species per user
     */
    @Autowired
    public DailyStatsController(
            InteractionService interactionService,
            UserService userService) {
        this.interactionService = interactionService;
        this.userService = userService;
    }

    /**
     * Returns hourly buckets ({@code 8h..20h}) for single-day ranges or daily buckets
     * ({@code yyyy-MM-dd}) for multi-day ranges. Defaults to the current day if dates are omitted.
     *
     * @param speciesId optional species identifier filter
     * @param startDate optional inclusive start timestamp
     * @param endDate   optional inclusive end timestamp
     * @param request   current HTTP request carrying JWT security attributes
     * @return {@code 200 OK} with ordered {@link DailyDataDTO} list
     */
    @GetMapping
    public ResponseEntity<List<DailyDataDTO>> getDailyStats(
            @RequestParam(value = "speciesId", required = false) Integer speciesId,
            @RequestParam(value = "startDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(value = "endDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            HttpServletRequest request) {
        AuthenticatedActor actor = requireAuthenticatedUser(request);

        LocalDateTime effectiveStart;
        LocalDateTime effectiveEnd;
        if (startDate != null && endDate != null) {
            effectiveStart = startDate;
            effectiveEnd = endDate;
        } else {
            LocalDate today = LocalDate.now();
            effectiveStart = today.atStartOfDay();
            effectiveEnd = today.atTime(23, 59, 59);
        }

        if (effectiveEnd.isBefore(effectiveStart)) {
            throw new IllegalArgumentException("endDate must not be earlier than startDate.");
        }

        Set<Integer> targetSpeciesIds = resolveAuthorizedSpeciesScope(actor, speciesId);

        List<Interaction> interactions = fetchScopedInteractions(targetSpeciesIds).stream()
                .filter(i -> i.getTriggeredAt() != null
                        && !i.getTriggeredAt().isBefore(effectiveStart)
                        && !i.getTriggeredAt().isAfter(effectiveEnd))
                .collect(Collectors.toList());

        boolean isMultiDay = ChronoUnit.HOURS.between(effectiveStart, effectiveEnd) > 24;
        Map<String, Integer> buckets = new LinkedHashMap<>();

        if (!isMultiDay) {
            for (int hour = START_HOUR; hour <= END_HOUR; hour++) {
                buckets.put(hour + "h", 0);
            }
            for (Interaction interaction : interactions) {
                int hour = interaction.getTriggeredAt().getHour();
                if (hour >= START_HOUR && hour <= END_HOUR) {
                    String key = hour + "h";
                    buckets.put(key, buckets.get(key) + 1);
                }
            }
        } else {
            LocalDate currentDay = effectiveStart.toLocalDate();
            LocalDate lastDay = effectiveEnd.toLocalDate();
            while (!currentDay.isAfter(lastDay)) {
                buckets.put(currentDay.format(DAY_FORMATTER), 0);
                currentDay = currentDay.plusDays(1);
            }
            for (Interaction interaction : interactions) {
                String dayKey = interaction.getTriggeredAt().toLocalDate().format(DAY_FORMATTER);
                if (buckets.containsKey(dayKey)) {
                    buckets.put(dayKey, buckets.get(dayKey) + 1);
                }
            }
        }

        List<DailyDataDTO> result = new ArrayList<>(buckets.size());
        for (Map.Entry<String, Integer> entry : buckets.entrySet()) {
            result.add(new DailyDataDTO(entry.getKey(), entry.getValue()));
        }
        return ResponseEntity.ok(result);
    }

    private List<Interaction> fetchScopedInteractions(Set<Integer> targetSpeciesIds) {
        if (targetSpeciesIds == null) {
            return interactionService.getInteractions(0, GLOBAL_QUERY_LIMIT).getContent();
        }
        return targetSpeciesIds.stream()
                .flatMap(id -> interactionService.getInteractionsBySpecies(id).stream())
                .collect(Collectors.toList());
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
            throw new InsufficientAuthenticationException("Authentication required to view daily stats.");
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