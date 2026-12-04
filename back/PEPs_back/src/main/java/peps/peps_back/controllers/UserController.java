package peps.peps_back.controllers;

import java.util.List;
import java.util.Map;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import peps.peps_back.domain.User;
import peps.peps_back.dto.ChangePasswordRequest;
import peps.peps_back.dto.CreateUserRequest;
import peps.peps_back.dto.UpdateUserRequest;
import peps.peps_back.dto.UserDTO;
import peps.peps_back.services.AuditService;
import peps.peps_back.services.UserService;

/**
 * REST controller for administrative user management ({@code /users}).
 * All endpoints enforce {@code ROLE_ADMIN} authorization and log
 * mutations via {@link AuditService}.
 *
 * @author Franco Valdebenito
 * @version 2.0
 */
@RestController
@RequestMapping("/users")
public class UserController {

    private static final Logger LOGGER = LoggerFactory.getLogger(UserController.class);

    private final UserService userService;
    private final AuditService auditService;

    /**
     * Constructor for dependency injection.
     *
     * @param userService  service managing user persistence and RBAC rules
     * @param auditService service recording administrative audit trails
     */
    @Autowired
    public UserController(UserService userService, AuditService auditService) {
        this.userService = userService;
        this.auditService = auditService;
    }

    /**
     * Lists all registered users in the system.
     *
     * @param request current HTTP request carrying JWT security attributes
     * @return {@code 200 OK} with list of {@link UserDTO} projections
     */
    @GetMapping
    public ResponseEntity<List<UserDTO>> getAllUsers(HttpServletRequest request) {
        requireAdmin(request);
        List<UserDTO> users = userService.getAllUsers().stream()
                .map(UserDTO::fromEntity)
                .collect(Collectors.toList());
        return ResponseEntity.ok(users);
    }

    /**
     * Retrieves a single user profile by its identifier.
     *
     * @param id      target user ID
     * @param request current HTTP request carrying JWT security attributes
     * @return {@code 200 OK} with {@link UserDTO}
     */
    @GetMapping("/{id}")
    public ResponseEntity<UserDTO> getUserById(
            @PathVariable("id") Integer id,
            HttpServletRequest request) {
        requireAdmin(request);
        User user = userService.getUserById(id);
        return ResponseEntity.ok(UserDTO.fromEntity(user));
    }

    /**
     * Creates a new user account with optional supervised species assignments.
     *
     * @param createRequest inbound user creation payload
     * @param request       current HTTP request carrying JWT security attributes
     * @return {@code 201 Created} with the created {@link UserDTO}
     */
    @PostMapping
    public ResponseEntity<UserDTO> createUser(
            @RequestBody CreateUserRequest createRequest,
            HttpServletRequest request) {
        Integer actorUserId = requireAdmin(request);
        if (createRequest == null) {
            throw new IllegalArgumentException("User creation payload must not be null.");
        }

        User newUser = new User(
                createRequest.getLogin(),
                createRequest.getPassword(),
                createRequest.getRole()
        );
        newUser.setIsActive(createRequest.getIsActive());

        User created = userService.createUser(newUser, createRequest.getSpeciesIds());
        auditService.logEntityAction(
                actorUserId,
                "CREATE",
                "User",
                created.getUserId(),
                "Created user '" + created.getLogin() + "' with role " + created.getRole()
        );

        LOGGER.info("Admin user {} created user '{}' (ID: {})",
                actorUserId, created.getLogin(), created.getUserId());
        return ResponseEntity.status(HttpStatus.CREATED).body(UserDTO.fromEntity(created));
    }

    /**
     * Updates an existing user's profile, role, active flag or supervised species.
     *
     * @param id            target user ID
     * @param updateRequest inbound user update payload
     * @param request       current HTTP request carrying JWT security attributes
     * @return {@code 200 OK} with updated {@link UserDTO}
     */
    @PutMapping("/{id}")
    public ResponseEntity<UserDTO> updateUser(
            @PathVariable("id") Integer id,
            @RequestBody UpdateUserRequest updateRequest,
            HttpServletRequest request) {
        Integer actorUserId = requireAdmin(request);
        if (updateRequest == null) {
            throw new IllegalArgumentException("User update payload must not be null.");
        }

        User updated = userService.updateUser(
                id,
                updateRequest.getLogin(),
                updateRequest.getRole(),
                updateRequest.getIsActive(),
                updateRequest.getSpeciesIds()
        );

        auditService.logEntityAction(
                actorUserId,
                "UPDATE",
                "User",
                updated.getUserId(),
                "Updated user '" + updated.getLogin() + "' (role=" + updated.getRole()
                        + ", isActive=" + updated.getIsActive() + ")"
        );

        return ResponseEntity.ok(UserDTO.fromEntity(updated));
    }

    /**
     * Resets or updates the password for a target user account.
     *
     * @param id              target user ID
     * @param passwordRequest inbound password change payload
     * @param request         current HTTP request carrying JWT security attributes
     * @return {@code 200 OK} confirmation message
     */
    @PutMapping("/{id}/password")
    public ResponseEntity<Map<String, String>> changePassword(
            @PathVariable("id") Integer id,
            @RequestBody ChangePasswordRequest passwordRequest,
            HttpServletRequest request) {
        Integer actorUserId = requireAdmin(request);
        if (passwordRequest == null) {
            throw new IllegalArgumentException("Password change payload must not be null.");
        }

        userService.changePassword(id, passwordRequest.getNewPassword());
        auditService.logEntityAction(
                actorUserId,
                "UPDATE_PASSWORD",
                "User",
                id,
                "Updated password for user ID " + id
        );

        return ResponseEntity.ok(Map.of("message", "Password updated successfully."));
    }

    /**
     * Replaces the supervised species list for a target user account.
     *
     * @param id         target user ID
     * @param speciesIds list of species IDs to assign
     * @param request    current HTTP request carrying JWT security attributes
     * @return {@code 200 OK} with updated {@link UserDTO}
     */
    @PutMapping("/{id}/species")
    public ResponseEntity<UserDTO> updateUserSpecies(
            @PathVariable("id") Integer id,
            @RequestBody List<Integer> speciesIds,
            HttpServletRequest request) {
        Integer actorUserId = requireAdmin(request);

        User updated = userService.updateUserSpecies(id, speciesIds);
        auditService.logEntityAction(
                actorUserId,
                "UPDATE_SPECIES",
                "User",
                updated.getUserId(),
                "Assigned " + updated.getSupervisedSpecies().size()
                        + " supervised species to user '" + updated.getLogin() + "'"
        );

        return ResponseEntity.ok(UserDTO.fromEntity(updated));
    }

    private Integer requireAdmin(HttpServletRequest request) {
        Object roleAttr = request.getAttribute("role");
        if (roleAttr == null) {
            throw new InsufficientAuthenticationException("Authentication required: missing user role.");
        }
        if (!UserService.ROLE_ADMIN.equals(roleAttr.toString())) {
            throw new AccessDeniedException("Access denied: administrator privileges required.");
        }
        Object userIdAttr = request.getAttribute("userId");
        if (userIdAttr instanceof Number) {
            return ((Number) userIdAttr).intValue();
        }
        return null;
    }
}