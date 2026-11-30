package peps.peps_back.controllers;

import java.util.List;
import java.util.stream.Collectors;
import javax.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import peps.peps_back.dto.AuditLogDTO;
import peps.peps_back.services.AuditService;
import peps.peps_back.services.UserService;

/**
 * REST controller for querying system and security audit trails ({@code /audit-logs}).
 * Strictly restricted to {@code ROLE_ADMIN} under the Principle of Least Privilege.
 *
 * @author Franco Valdebenito
 * @version 2.0
 */
@RestController
@RequestMapping("/audit-logs")
public class AuditLogController {

    private final AuditService auditService;

    /**
     * Constructor for dependency injection.
     *
     * @param auditService service querying persisted audit trail entries
     */
    @Autowired
    public AuditLogController(AuditService auditService) {
        this.auditService = auditService;
    }

    /**
     * Retrieves audit log entries, optionally filtered by actor {@code userId}.
     *
     * @param userId  optional user ID filter (returns all logs when {@code null})
     * @param request current HTTP request carrying JWT security attributes
     * @return {@code 200 OK} with list of {@link AuditLogDTO}
     */
    @GetMapping
    public ResponseEntity<List<AuditLogDTO>> getAuditLogs(
            @RequestParam(value = "userId", required = false) Integer userId,
            HttpServletRequest request) {
        requireAdminRole(request);

        List<AuditLogDTO> logs = auditService.getAuditLogs(userId).stream()
                .map(AuditLogDTO::fromEntity)
                .collect(Collectors.toList());
        return ResponseEntity.ok(logs);
    }

    private void requireAdminRole(HttpServletRequest request) {
        Object userIdAttr = request.getAttribute("userId");
        Object roleAttr = request.getAttribute("role");
        if (!(userIdAttr instanceof Number) || roleAttr == null) {
            throw new InsufficientAuthenticationException("Authentication required to view audit logs.");
        }
        if (!UserService.ROLE_ADMIN.equals(roleAttr.toString())) {
            throw new AccessDeniedException(
                    "Access denied: administrator privileges required to inspect audit logs.");
        }
    }
}