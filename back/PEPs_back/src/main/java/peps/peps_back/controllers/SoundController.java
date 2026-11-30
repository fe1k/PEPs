package peps.peps_back.controllers;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import peps.peps_back.domain.Sound;
import peps.peps_back.dto.SoundDTO;
import peps.peps_back.services.AuditService;
import peps.peps_back.services.SoundService;
import peps.peps_back.services.UserService;

/**
 * REST controller for audio catalog management ({@code /sounds}), asynchronous
 * MinIO/Redis ingestion, binary audio streaming and ESP32 audio preparation.
 *
 * @author Franco Valdebenito
 * @version 2.0
 */
@RestController
@RequestMapping("/sounds")
public class SoundController {

    private static final Logger LOGGER = LoggerFactory.getLogger(SoundController.class);

    private final SoundService soundService;
    private final AuditService auditService;

    /**
     * Constructor for dependency injection.
     *
     * @param soundService service handling audio persistence, MinIO storage, and Redis jobs
     * @param auditService service recording audio catalog mutations
     */
    @Autowired
    public SoundController(SoundService soundService, AuditService auditService) {
        this.soundService = soundService;
        this.auditService = auditService;
    }

    /**
     * Lists all catalog sounds, optionally filtered by {@code soundType}.
     *
     * @param type    optional sound type filter (e.g., {@code AMBIENT}, {@code EFFECT})
     * @param request current HTTP request carrying JWT security attributes
     * @return {@code 200 OK} with list of {@link SoundDTO}
     */
    @GetMapping
    public ResponseEntity<List<SoundDTO>> listSounds(
            @RequestParam(value = "type", required = false) String type,
            HttpServletRequest request) {
        requireAuthenticatedUser(request);

        List<Sound> sounds = (type != null && !type.isBlank())
                ? soundService.getSoundsByType(type)
                : soundService.getAllSounds();

        List<SoundDTO> dtos = sounds.stream()
                .map(SoundDTO::fromEntity)
                .collect(Collectors.toList());
        return ResponseEntity.ok(dtos);
    }

    /**
     * Retrieves metadata for a single sound by its primary key.
     *
     * @param id      sound identifier
     * @param request current HTTP request carrying JWT security attributes
     * @return {@code 200 OK} with {@link SoundDTO}
     */
    @GetMapping("/{id}")
    public ResponseEntity<SoundDTO> getSoundById(
                @PathVariable("id") Integer id,
            HttpServletRequest request) {
        requireAuthenticatedUser(request);
        Sound sound = soundService.getSoundById(id);
        return ResponseEntity.ok(SoundDTO.fromEntity(sound));
    }

    /**
     * Streams the raw binary audio file stored in MinIO for web playback or download.
     *
     * @param id      sound identifier
     * @param request current HTTP request carrying JWT security attributes
     * @return {@code 200 OK} with audio bytes and matching MIME {@code Content-Type}
     */
    @GetMapping("/{id}/file")
    public ResponseEntity<byte[]> downloadSoundFile(
            @PathVariable("id") Integer id,
            HttpServletRequest request) {
        requireAuthenticatedUser(request);

        Sound sound = soundService.getSoundById(id);
        byte[] audioBytes = soundService.downloadSoundFile(id);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(resolveAudioMediaType(sound.getExtension()));
        String filename = sanitizeFilename(sound.getName(), sound.getExtension());
        headers.setContentDisposition(ContentDisposition.inline().filename(filename).build());
        headers.setContentLength(audioBytes.length);

        return new ResponseEntity<>(audioBytes, headers, HttpStatus.OK);
    }

    /**
     * Uploads a new audio file via {@code multipart/form-data}, registers metadata
     * and dispatches an asynchronous validation/storage pipeline job to Redis Streams.
     *
     * @param file            uploaded audio file
     * @param name            optional display name (defaults to original filename without extension)
     * @param soundType       semantic category (defaults to {@code AMBIENT})
     * @param durationSeconds optional duration in seconds
     * @param request         current HTTP request carrying JWT security attributes
     * @return {@code 202 Accepted} with {@link SoundDTO} representing the queued audio
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<SoundDTO> uploadSound(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "name", required = false) String name,
            @RequestParam(value = "soundType", defaultValue = "AMBIENT") String soundType,
            @RequestParam(value = "durationSeconds", required = false) Integer durationSeconds,
            HttpServletRequest request) {
        Integer actorUserId = requireEditorRole(request);

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Uploaded audio file must not be empty.");
        }

        String originalFilename = file.getOriginalFilename();
        String extension = extractExtension(originalFilename);
        String resolvedName = (name != null && !name.isBlank())
                ? name.trim()
                : stripExtension(originalFilename);

        byte[] fileBytes;
        try {
            fileBytes = file.getBytes();
        } catch (IOException ex) {
            throw new IllegalArgumentException("Unable to read uploaded audio file bytes.", ex);
        }

        Sound created = soundService.registerNewSound(
                resolvedName,
                soundType,
                extension,
                durationSeconds,
                fileBytes
        );

        auditService.logEntityAction(
                actorUserId,
                "UPLOAD",
                "Sound",
                created.getSoundId(),
                "Queued sound '" + created.getName() + "' (" + extension + ") for async storage"
        );

        LOGGER.info("User {} uploaded sound '{}' (ID: {})",
                actorUserId, created.getName(), created.getSoundId());
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(SoundDTO.fromEntity(created));
    }

    /**
     * Requests asynchronous audio transcoding (16 kHz Mono WAV) for ESP32 device playback.
     *
     * @param id      sound identifier
     * @param request current HTTP request carrying JWT security attributes
     * @return {@code 202 Accepted} with Redis preparation {@code jobId}
     */
    @PostMapping("/{id}/prepare")
    public ResponseEntity<Map<String, Object>> prepareAudioForDevice(
            @PathVariable("id") Integer id,
            HttpServletRequest request) {
        requireEditorRole(request);
        String jobId = soundService.requestDeviceAudioPreparation(id);
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(Map.of("jobId", jobId, "soundId", id));
    }

    /**
     * Deletes a sound from both MinIO object storage and PostgreSQL.
     *
     * @param id      sound identifier
     * @param request current HTTP request carrying JWT security attributes
     * @return {@code 204 No Content}
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteSound(
            @PathVariable("id") Integer id,
            HttpServletRequest request) {
        Integer actorUserId = requireEditorRole(request);

        soundService.deleteSound(id);
        auditService.logEntityAction(
                actorUserId,
                "DELETE",
                "Sound",
                id,
                "Deleted sound ID " + id
        );

        LOGGER.info("User {} deleted sound ID {}", actorUserId, id);
        return ResponseEntity.noContent().build();
    }

    private void requireAuthenticatedUser(HttpServletRequest request) {
        Object userIdAttr = request.getAttribute("userId");
        Object roleAttr = request.getAttribute("role");
        if (!(userIdAttr instanceof Number) || roleAttr == null) {
            throw new InsufficientAuthenticationException("Authentication required to access sounds.");
        }
    }

    private Integer requireEditorRole(HttpServletRequest request) {
        Object userIdAttr = request.getAttribute("userId");
        Object roleAttr = request.getAttribute("role");
        if (!(userIdAttr instanceof Number) || roleAttr == null) {
            throw new InsufficientAuthenticationException("Authentication required to manage sounds.");
        }
        String role = roleAttr.toString();
        if (!UserService.ROLE_ADMIN.equals(role) && !UserService.ROLE_SOIGNEUR.equals(role)) {
            throw new AccessDeniedException(
                    "Access denied: administrator or caretaker privileges required.");
        }
        return ((Number) userIdAttr).intValue();
    }

    private String extractExtension(String filename) {
        if (filename == null || !filename.contains(".")) {
            throw new IllegalArgumentException("Uploaded file must include a valid audio extension.");
        }
        String ext = filename.substring(filename.lastIndexOf('.') + 1).trim().toLowerCase();
        if (ext.isEmpty()) {
            throw new IllegalArgumentException("Uploaded file extension must not be empty.");
        }
        return ext;
    }

    private String stripExtension(String filename) {
        if (filename == null || filename.isBlank()) {
            return "unnamed_sound";
        }
        int dotIndex = filename.lastIndexOf('.');
        return (dotIndex > 0) ? filename.substring(0, dotIndex) : filename;
    }

    private MediaType resolveAudioMediaType(String extension) {
        if (extension == null) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
        switch (extension.toLowerCase()) {
            case "wav":
                return MediaType.parseMediaType("audio/wav");
            case "mp3":
                return MediaType.parseMediaType("audio/mpeg");
            case "ogg":
                return MediaType.parseMediaType("audio/ogg");
            case "m4a":
                return MediaType.parseMediaType("audio/mp4");
            default:
                return MediaType.APPLICATION_OCTET_STREAM;
        }
    }

    private String sanitizeFilename(String name, String extension) {
        String base = (name == null || name.isBlank()) ? "audio" : name.replaceAll("[^a-zA-Z0-9._-]", "_");
        String ext = (extension == null || extension.isBlank()) ? "bin" : extension.toLowerCase();
        return base + "." + ext;
    }
}