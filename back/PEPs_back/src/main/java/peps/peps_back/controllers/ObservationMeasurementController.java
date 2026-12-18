package peps.peps_back.controllers;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import javax.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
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
import peps.peps_back.domain.IoTModule;
import peps.peps_back.domain.ObservationMeasurement;
import peps.peps_back.domain.Species;
import peps.peps_back.domain.User;
import peps.peps_back.dto.IngestMeasurementRequest;
import peps.peps_back.dto.ObservationMeasurementDTO;
import peps.peps_back.services.AuditService;
import peps.peps_back.services.IoTModuleService;
import peps.peps_back.services.ObservationMeasurementService;
import peps.peps_back.services.UserService;

/**
 * REST controller for {@link ObservationMeasurement} ingestion and retrieval
 * ({@code /measurements}), supporting automated external/IoT telemetry and
 * manual staff observations with multi-species isolation.
 *
 * @author Franco Valdebenito
 * @version 1.0
 */
@RestController
@RequestMapping("/measurements")
public class ObservationMeasurementController {

    private static final Logger LOGGER = LoggerFactory.getLogger(ObservationMeasurementController.class);

    private final ObservationMeasurementService observationMeasurementService;
    private final IoTModuleService ioTModuleService;
    private final UserService userService;
    private final AuditService auditService;

    /**
     * Constructor for dependency injection.
     *
     * @param observationMeasurementService service handling measurement validation and persistence
     * @param ioTModuleService              service resolving optional transmitting IoT modules
     * @param userService                   service verifying species access and resolving recording users
     * @param auditService                  service recording manual observation entries
     */
    @Autowired
    public ObservationMeasurementController(
            ObservationMeasurementService observationMeasurementService,
            IoTModuleService ioTModuleService,
            UserService userService,
            AuditService auditService) {
        this.observationMeasurementService = observationMeasurementService;
        this.ioTModuleService = ioTModuleService;
        this.userService = userService;
        this.auditService = auditService;
    }

    /**
     * Ingests a new scientific observation or sensor/external measurement.
     * Accepts automated payloads from IoT devices / external bridges (without user JWT)
     * as well as manual entries from {@code ROLE_ADMIN} and authorized {@code ROLE_SOIGNEUR} users.
     *
     * @param dataRequest inbound measurement payload
     * @param request     current HTTP request
     * @return {@code 201 Created} with persisted {@link ObservationMeasurementDTO}
     */
    @PostMapping
    public ResponseEntity<ObservationMeasurementDTO> ingestMeasurement(
            @RequestBody IngestMeasurementRequest dataRequest,
            HttpServletRequest request) {
        if (dataRequest == null) {
            throw new IllegalArgumentException("Measurement payload must not be null.");
        }

        AuthenticatedActor actor = extractOptionalActor(request);
        if (actor != null) {
            if (UserService.ROLE_CHERCHEUR.equals(actor.role)) {
                throw new AccessDeniedException(
                        "Access denied: researchers have read-only access to measurements.");
            }
            if (!UserService.ROLE_ADMIN.equals(actor.role)
                    && !UserService.ROLE_SOIGNEUR.equals(actor.role)) {
                throw new AccessDeniedException("Access denied: insufficient privileges.");
            }
        }

        ObservationMeasurement measurement = new ObservationMeasurement();
        measurement.setDataSource(resolveDataSource(dataRequest.getDataSource(), actor != null));
        measurement.setMeasurementType(dataRequest.getMeasurementType());
        measurement.setNumericValue(dataRequest.getNumericValue());
        measurement.setTextValue(dataRequest.getTextValue());
        measurement.setJsonData(dataRequest.getJsonData());
        measurement.setRecordedAt(dataRequest.getRecordedAt());

        IoTModule module = null;
        if (dataRequest.getModuleId() != null) {
            module = ioTModuleService.getModuleById(dataRequest.getModuleId());
            measurement.setModule(module);
        }

        Integer resolvedSpeciesId = dataRequest.getSpeciesId();
        if (resolvedSpeciesId == null && module != null && module.getSpecies() != null) {
            resolvedSpeciesId = module.getSpecies().getSpeciesId();
        }

        if (actor != null) {
            verifySpeciesIdAccess(actor, resolvedSpeciesId);
            User author = userService.getUserById(actor.userId);
            measurement.setUser(author);
        }

        if (resolvedSpeciesId != null) {
            Species speciesRef = new Species("species-ref", null);
            speciesRef.setSpeciesId(resolvedSpeciesId);
            measurement.setSpecies(speciesRef);
        }

        ObservationMeasurement saved = observationMeasurementService.ingestMeasurement(measurement);

        if (actor != null) {
            auditService.logEntityAction(
                    actor.userId,
                    "INGEST_MEASUREMENT",
                    "ObservationMeasurement",
                    saved.getObservationId(),
                    "Recorded manual observation '" + saved.getMeasurementType()
                            + "' for species ID " + resolvedSpeciesId
            );
            LOGGER.info("User {} ingested measurement {} (speciesId={})",
                    actor.userId, saved.getObservationId(), resolvedSpeciesId);
        } else {
            LOGGER.debug("Automated source '{}' ingested measurement {} (speciesId={})",
                    saved.getDataSource(), saved.getObservationId(), resolvedSpeciesId);
        }

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ObservationMeasurementDTO.fromEntity(saved));
    }

    /**
     * Retrieves all observation measurements for a species via query parameter
     * ({@code GET /measurements?speciesId=1}) after enforcing multi-species isolation.
     *
     * @param speciesId target species identifier
     * @param request   current HTTP request carrying JWT security attributes
     * @return {@code 200 OK} with list of {@link ObservationMeasurementDTO}
     */
    @GetMapping
    public ResponseEntity<List<ObservationMeasurementDTO>> getMeasurementsBySpeciesParam(
            @RequestParam("speciesId") Integer speciesId,
            HttpServletRequest request) {
        return fetchSpeciesMeasurements(speciesId, request);
    }

    /**
     * Retrieves all observation measurements for a species via path variable
     * ({@code GET /measurements/species/1}) after enforcing multi-species isolation.
     *
     * @param speciesId target species identifier
     * @param request   current HTTP request carrying JWT security attributes
     * @return {@code 200 OK} with list of {@link ObservationMeasurementDTO}
     */
    @GetMapping("/species/{speciesId}")
    public ResponseEntity<List<ObservationMeasurementDTO>> getMeasurementsBySpecies(
            @PathVariable("speciesId") Integer speciesId,
            HttpServletRequest request) {
        return fetchSpeciesMeasurements(speciesId, request);
    }

    private ResponseEntity<List<ObservationMeasurementDTO>> fetchSpeciesMeasurements(
            Integer speciesId,
            HttpServletRequest request) {
        AuthenticatedActor actor = requireAuthenticatedUser(request);
        verifySpeciesIdAccess(actor, speciesId);

        List<ObservationMeasurementDTO> results = observationMeasurementService
                .getMeasurementsBySpecies(speciesId).stream()
                .map(ObservationMeasurementDTO::fromEntity)
                .collect(Collectors.toList());
        return ResponseEntity.ok(results);
    }

    private String resolveDataSource(String requestedSource, boolean isHumanActor) {
        if (requestedSource != null && !requestedSource.isBlank()) {
            return requestedSource.trim();
        }
        return isHumanActor
                ? ObservationMeasurementService.SOURCE_MANUAL
                : ObservationMeasurementService.SOURCE_IOT_MODULE;
    }

    private AuthenticatedActor requireAuthenticatedUser(HttpServletRequest request) {
        AuthenticatedActor actor = extractOptionalActor(request);
        if (actor == null) {
            throw new InsufficientAuthenticationException(
                    "Authentication required to query observation measurements.");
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

    private void verifySpeciesIdAccess(AuthenticatedActor actor, Integer speciesId) {
        if (UserService.ROLE_ADMIN.equals(actor.role)) {
            return;
        }
        Set<Integer> allowedSpeciesIds = userService.getUserSpecies(actor.userId).stream()
                .map(Species::getSpeciesId)
                .collect(Collectors.toSet());
        if (speciesId == null || !allowedSpeciesIds.contains(speciesId)) {
            throw new AccessDeniedException(
                    "Access denied: user is not authorized for species ID " + speciesId);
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