package peps.peps_back.controllers;

import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lightweight public liveness endpoint ({@code GET /health}) used by Docker
 * healthchecks and reverse-proxy readiness probes.
 *
 * @author Franco Valdebenito
 * @version 1.0
 */
@RestController
@RequestMapping("/health")
public class HealthController {

    /**
     * Reports backend service availability without requiring JWT authentication.
     *
     * @return {@code 200 OK} with service status map
     */
    @GetMapping
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("status", "UP", "service", "PEPs_back"));
    }
}