package peps.peps_back.controllers;

import java.io.IOException;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import peps.peps_back.domain.Sound;
import peps.peps_back.services.AudioJobPublisher;
import peps.peps_back.services.SoundService;
import javax.servlet.http.HttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import peps.peps_back.services.UserService;

/**
 * REST Controller for interacting with the asynchronous Redis/MinIO Audio Infrastructure.
 *
 * <p>Only active in the {@code audio-worker} Spring profile so Nginx can route
 * {@code /api/audio/*} traffic exclusively to the {@code backend-audio} replica.</p>
 *
 * @author Santiago Alexander RODRIGUEZ TRIANA and Franco Valdebenito
 * @version 2.0
 */
@RestController
@RequestMapping("/audio")
@Profile("audio-worker")
public class RedisAudioController {

    private static final Logger LOGGER = LoggerFactory.getLogger(RedisAudioController.class);

    private final AudioJobPublisher audioJobPublisher;
    private final SoundService soundService;
    private final RedisTemplate<String, Object> redisTemplate;

    /**
     * Constructor for dependency injection.
     *
     * @param audioJobPublisher Redis Streams job publisher
     * @param soundService      service validating sound metadata existence
     * @param redisTemplate     Redis template used to poll prepared ESP32 audio payloads
     */
    @Autowired
    public RedisAudioController(
            AudioJobPublisher audioJobPublisher,
            SoundService soundService,
            RedisTemplate<String, Object> redisTemplate) {
        this.audioJobPublisher = audioJobPublisher;
        this.soundService = soundService;
        this.redisTemplate = redisTemplate;
    }

    /**
     * Accepts a multipart audio file and a Sound ID, encodes the bytes as Base-64,
     * and publishes an upload job onto {@code upload-audio-stream}.
     *
     * @param soundId primary key of the existing {@link Sound} metadata row
     * @param file    audio file payload ({@code multipart/form-data})
     * @return {@code 202 Accepted} with {@code jobId} and {@code soundId}
     */
    @PostMapping("/upload")
    public ResponseEntity<Map<String, String>> triggerUploadJob(
            @RequestParam("soundId") Integer soundId,
            @RequestParam("file") MultipartFile file,
            HttpServletRequest request) {
        requireEditorRole(request);
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Uploaded audio file must not be empty.");
        }

        Sound sound = soundService.getSoundById(soundId);

        byte[] fileBytes;
        try {
            fileBytes = file.getBytes();
        } catch (IOException ex) {
            throw new IllegalArgumentException("Unable to read uploaded audio file bytes.", ex);
        }

        String jobId = UUID.randomUUID().toString();
        String audioBase64 = Base64.getEncoder().encodeToString(fileBytes);
        String contentType = (file.getContentType() != null && !file.getContentType().isBlank())
                ? file.getContentType()
                : "application/octet-stream";

        audioJobPublisher.publishUploadJob(
                jobId,
                soundId,
                sound.getName(),
                audioBase64,
                contentType
        );
        LOGGER.info("Queued upload job {} for soundId {} ('{}')", jobId, soundId, sound.getName());

        Map<String, String> response = new LinkedHashMap<>();
        response.put("jobId", jobId);
        response.put("soundId", String.valueOf(soundId));
        response.put("message", "Upload job queued successfully.");
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
    }

    private void requireEditorRole(HttpServletRequest request) {
        Object userIdAttr = request.getAttribute("userId");
        Object roleAttr = request.getAttribute("role");
        if (!(userIdAttr instanceof Number) || roleAttr == null) {
            throw new InsufficientAuthenticationException("Authentication required to upload audio.");
        }
        String role = roleAttr.toString();
        if (!UserService.ROLE_ADMIN.equals(role) && !UserService.ROLE_SOIGNEUR.equals(role)) {
            throw new AccessDeniedException(
                    "Access denied: administrator or caretaker privileges required.");
        }
    }

    /**
     * Queues an asynchronous audio retrieval and ESP32 transcoding job for the given Sound.
     *
     * @param soundId primary key of the {@link Sound} to retrieve
     * @return {@code 202 Accepted} with correlation {@code jobId}
     */
    @PostMapping("/download/{soundId}")
    public ResponseEntity<Map<String, String>> triggerDownloadJob(
            @PathVariable("soundId") Integer soundId) {
        soundService.getSoundById(soundId);

        String jobId = UUID.randomUUID().toString();
        audioJobPublisher.publishRetrievalJob(jobId, soundId);
        LOGGER.info("Queued download job {} for soundId {}", jobId, soundId);

        Map<String, String> response = new LinkedHashMap<>();
        response.put("jobId", jobId);
        response.put("message", "Download job queued. Poll /audio/download/status/" + jobId);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
    }

    /**
     * Polls Redis for the result of a previously queued device audio download job.
     *
     * @param jobId correlation ID returned by {@link #triggerDownloadJob(Integer)}
     * @return {@code 202 Accepted} while processing, {@code 200 OK} with Base-64 audio
     *         when ready, or {@code 500 Internal Server Error} on worker failure
     */
    @GetMapping("/download/status/{jobId}")
    public ResponseEntity<Map<String, String>> getDownloadStatus(
            @PathVariable("jobId") String jobId) {
        Object result = redisTemplate.opsForValue().get("ready-audio:" + jobId);

        Map<String, String> response = new LinkedHashMap<>();
        if (result == null) {
            response.put("status", "PROCESSING");
            response.put("jobId", jobId);
            return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
        }

        String value = result.toString();
        if (value.startsWith("ERROR:")) {
            response.put("status", "ERROR");
            response.put("detail", value.substring(6));
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }

        response.put("status", "READY");
        response.put("jobId", jobId);
        response.put("audioBase64", value);
        return ResponseEntity.ok(response);
    }
}