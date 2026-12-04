package peps.peps_back.controllers;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.stream.Collectors;
import javax.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import peps.peps_back.domain.Species;
import peps.peps_back.services.AuditService;
import peps.peps_back.services.ExportService;
import peps.peps_back.services.UserService;

/**
 * REST controller for scientific and operational CSV data exports ({@code /exports}),
 * enforcing multi-species data isolation and recording export audit trails.
 *
 * @author Franco Valdebenito
 * @version 1.0
 */
@RestController
@RequestMapping("/exports")
public class ExportController {

    private static final Logger LOGGER = LoggerFactory.getLogger(ExportController.class);
    private static final DateTimeFormatter FILE_DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMdd_HHmm");

    private final ExportService exportService;
    private final UserService userService;
    private final AuditService auditService;

    /**
     * Constructor for dependency injection.
     *
     * @param exportService service generating RFC 4180 UTF-8 CSV reports
     * @param userService   service resolving supervised species per user
     * @param auditService  service recording data export events
     */
    @Autowired
    public ExportController(
            ExportService exportService,
            UserService userService,
            AuditService auditService) {
        this.exportService = exportService;
        this.userService = userService;
        this.auditService = auditService;
    }

    /**
     * Exports a consolidated CSV report of interactions and scientific observations
     * for a given species and ISO-8601 time window.
     *
     * @param speciesId target species identifier
     * @param start     inclusive period start timestamp
     * @param end       inclusive period end timestamp
     * @param request   current HTTP request carrying JWT security attributes
     * @return {@code 200 OK} with downloadable {@code text/csv} attachment bytes
     */
    @GetMapping("/csv")
    public ResponseEntity<byte[]> exportCsvReport(
            @RequestParam("speciesId") Integer speciesId,
            @RequestParam("start") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @RequestParam("end") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end,
            HttpServletRequest request) {
        AuthenticatedActor actor = requireAuthenticatedUser(request);

        if (speciesId == null || start == null || end == null) {
            throw new IllegalArgumentException("speciesId, start, and end parameters are required.");
        }
        if (end.isBefore(start)) {
            throw new IllegalArgumentException("End timestamp must not be earlier than start timestamp.");
        }

        verifySpeciesAccess(actor, speciesId);

        byte[] csvBytes = exportService.exportCsvReport(speciesId, start, end);

        String filename = String.format(
                "peps_report_species_%d_%s_to_%s.csv",
                speciesId,
                start.format(FILE_DATE_FORMAT),
                end.format(FILE_DATE_FORMAT)
        );

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(new MediaType("text", "csv", StandardCharsets.UTF_8));
        headers.setContentDisposition(ContentDisposition.attachment().filename(filename).build());
        headers.setContentLength(csvBytes.length);

        auditService.logEntityAction(
                actor.userId,
                "EXPORT_CSV",
                "Species",
                speciesId,
                "Exported CSV report for species ID " + speciesId
                        + " (" + start + " to " + end + ")"
        );

        LOGGER.info("User {} exported CSV report '{}' ({} bytes)",
                actor.userId, filename, csvBytes.length);
        return new ResponseEntity<>(csvBytes, headers, HttpStatus.OK);
    }

    private AuthenticatedActor requireAuthenticatedUser(HttpServletRequest request) {
        Object userIdAttr = request.getAttribute("userId");
        Object roleAttr = request.getAttribute("role");
        if (!(userIdAttr instanceof Number) || roleAttr == null) {
            throw new InsufficientAuthenticationException("Authentication required to export reports.");
        }
        return new AuthenticatedActor(((Number) userIdAttr).intValue(), roleAttr.toString());
    }

    private void verifySpeciesAccess(AuthenticatedActor actor, Integer speciesId) {
        if (UserService.ROLE_ADMIN.equals(actor.role)) {
            return;
        }
        Set<Integer> allowedSpeciesIds = userService.getUserSpecies(actor.userId).stream()
                .map(Species::getSpeciesId)
                .collect(Collectors.toSet());
        if (!allowedSpeciesIds.contains(speciesId)) {
            throw new AccessDeniedException(
                    "Access denied: user is not authorized to export data for species ID " + speciesId);
        }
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