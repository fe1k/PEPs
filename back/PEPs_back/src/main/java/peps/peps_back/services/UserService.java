package peps.peps_back.services;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import peps.peps_back.domain.Species;
import peps.peps_back.domain.User;
import peps.peps_back.repositories.SpeciesRepository;
import peps.peps_back.repositories.UserRepository;
import peps.peps_back.security.JwtUtil;

/**
 * Service layer responsible for user authentication, account management,
 * and species-level access resolution within the PEP'S platform.
 *
 * @author Franco Valdebenito
 * @version 2.0
 */
@Service
@Transactional
public class UserService {

    private static final Logger LOGGER = LoggerFactory.getLogger(UserService.class);

    public static final String ROLE_ADMIN = "ROLE_ADMIN";
    public static final String ROLE_SOIGNEUR = "ROLE_SOIGNEUR";
    public static final String ROLE_CHERCHEUR = "ROLE_CHERCHEUR";

    private static final Set<String> ALLOWED_ROLES = Set.of(
            ROLE_ADMIN,
            ROLE_SOIGNEUR,
            ROLE_CHERCHEUR
    );
    private static final int MIN_PASSWORD_LENGTH = 6;

    private final UserRepository userRepository;
    private final SpeciesRepository speciesRepository;
    private final PasswordEncoder passwordEncoder;

    /**
     * Constructs a {@code UserService} using BCrypt password hashing.
     *
     * @param userRepository    repository for {@link User} persistence
     * @param speciesRepository repository for {@link Species} lookup
     */
    @Autowired
    public UserService(UserRepository userRepository, SpeciesRepository speciesRepository) {
        this(userRepository, speciesRepository, new BCryptPasswordEncoder());
    }

    /**
     * Package-private constructor used for injecting a custom or mock {@link PasswordEncoder}
     * in unit tests.
     *
     * @param userRepository    repository for {@link User} persistence
     * @param speciesRepository repository for {@link Species} lookup
     * @param passwordEncoder   password encoder used for BCrypt verification and hashing
     */
    UserService(
            UserRepository userRepository,
            SpeciesRepository speciesRepository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.speciesRepository = speciesRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Authenticates a user with login and raw password, returning a signed JWT token.
     *
     * @param login    user login handle
     * @param password plaintext password
     * @return signed JWT string
     * @throws IllegalArgumentException if login or password is null or blank
     * @throws BadCredentialsException  if the user does not exist, is inactive, or password mismatches
     */
    @Transactional(readOnly = true)
    public String authenticate(String login, String password) {
        if (login == null || login.isBlank()) {
            throw new IllegalArgumentException("Login must not be null or blank.");
        }
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("Password must not be null or blank.");
        }

        String normalizedLogin = login.trim();
        User user = userRepository.findByLogin(normalizedLogin)
                .orElseThrow(() -> {
                    LOGGER.warn("Authentication failed: unknown login '{}'", normalizedLogin);
                    return new BadCredentialsException("Invalid login or password.");
                });

        if (!Boolean.TRUE.equals(user.getIsActive())) {
            LOGGER.warn("Authentication failed: inactive account '{}'", normalizedLogin);
            throw new BadCredentialsException("User account is disabled.");
        }

        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            LOGGER.warn("Authentication failed: invalid password for '{}'", normalizedLogin);
            throw new BadCredentialsException("Invalid login or password.");
        }

        LOGGER.info("User '{}' authenticated successfully with role {}", normalizedLogin, user.getRole());
        return JwtUtil.generateToken(user.getUserId(), user.getLogin(), user.getRole());
    }

    /**
     * Retrieves a user entity by its unique login handle.
     *
     * @param login user login handle
     * @return matching {@link User} entity
     * @throws IllegalArgumentException if login is blank or user does not exist
     */
    @Transactional(readOnly = true)
    public User getUserByLogin(String login) {
        if (login == null || login.isBlank()) {
            throw new IllegalArgumentException("Login must not be null or blank.");
        }
        String normalizedLogin = login.trim();
        return userRepository.findByLogin(normalizedLogin)
                .orElseThrow(() -> new IllegalArgumentException("User not found with login: " + normalizedLogin));
    }

    /**
     * Retrieves a user entity by its unique primary key.
     *
     * @param userId unique user identifier
     * @return matching {@link User} entity
     * @throws IllegalArgumentException if {@code userId} is invalid or user does not exist
     */
    @Transactional(readOnly = true)
    public User getUserById(Integer userId) {
        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("User ID must be a positive integer.");
        }
        return userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found with ID: " + userId));
    }

    /**
     * Retrieves all registered user accounts.
     *
     * @return list of all {@link User} entities
     */
    @Transactional(readOnly = true)
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    /**
     * Creates and persists a new user account without modifying species assignments.
     *
     * @param newUser user entity carrying login, raw or pre-hashed password, and role
     * @return persisted {@link User} entity
     */
    public User createUser(User newUser) {
        return createUser(newUser, null);
    }

    /**
     * Creates and persists a new user account with optional supervised species assignments.
     *
     * @param newUser    user entity carrying login, raw or pre-hashed password, and role
     * @param speciesIds optional list of species IDs to assign to the user
     * @return persisted {@link User} entity
     * @throws IllegalArgumentException if validation fails or login is already taken
     */
    public User createUser(User newUser, List<Integer> speciesIds) {
        if (newUser == null) {
            throw new IllegalArgumentException("User payload must not be null.");
        }
        if (newUser.getLogin() == null || newUser.getLogin().isBlank()) {
            throw new IllegalArgumentException("User login must not be null or blank.");
        }
        if (newUser.getPasswordHash() == null || newUser.getPasswordHash().isBlank()) {
            throw new IllegalArgumentException("User password must not be null or blank.");
        }
        validateRole(newUser.getRole());

        String normalizedLogin = newUser.getLogin().trim();
        if (userRepository.existsByLogin(normalizedLogin)) {
            throw new IllegalArgumentException("Login '" + normalizedLogin + "' is already in use.");
        }

        newUser.setLogin(normalizedLogin);
        newUser.setRole(newUser.getRole().trim());

        String rawOrHashed = newUser.getPasswordHash();
        if (!isBcryptHash(rawOrHashed)) {
            newUser.setPasswordHash(passwordEncoder.encode(rawOrHashed));
        }

        if (newUser.getIsActive() == null) {
            newUser.setIsActive(true);
        }

        if (speciesIds != null) {
            newUser.setSupervisedSpecies(resolveSpeciesSet(speciesIds));
        }

        User saved = userRepository.save(newUser);
        LOGGER.info("Created new user '{}' with role {}", saved.getLogin(), saved.getRole());
        return saved;
    }

    /**
     * Updates mutable attributes of an existing user account.
     *
     * @param userId     target user identifier
     * @param login      new login handle (ignored if {@code null})
     * @param role       new RBAC role (ignored if {@code null})
     * @param isActive   new active status flag (ignored if {@code null})
     * @param speciesIds new supervised species IDs (ignored if {@code null})
     * @return updated {@link User} entity
     */
    public User updateUser(
            Integer userId,
            String login,
            String role,
            Boolean isActive,
            List<Integer> speciesIds) {
        User existing = getUserById(userId);

        if (login != null) {
            if (login.isBlank()) {
                throw new IllegalArgumentException("User login must not be blank.");
            }
            String normalizedLogin = login.trim();
            if (!normalizedLogin.equals(existing.getLogin()) && userRepository.existsByLogin(normalizedLogin)) {
                throw new IllegalArgumentException("Login '" + normalizedLogin + "' is already in use.");
            }
            existing.setLogin(normalizedLogin);
        }

        if (role != null) {
            validateRole(role);
            existing.setRole(role.trim());
        }

        if (isActive != null) {
            existing.setIsActive(isActive);
        }

        if (speciesIds != null) {
            existing.setSupervisedSpecies(resolveSpeciesSet(speciesIds));
        }

        User updated = userRepository.save(existing);
        LOGGER.info("Updated user ID {} ('{}')", updated.getUserId(), updated.getLogin());
        return updated;
    }

    /**
     * Replaces the supervised species assignments for a given user.
     *
     * @param userId     target user identifier
     * @param speciesIds list of species IDs to assign (empty or {@code null} clears assignments)
     * @return updated {@link User} entity
     */
    public User updateUserSpecies(Integer userId, List<Integer> speciesIds) {
        User existing = getUserById(userId);
        Set<Species> resolved = (speciesIds == null) ? new HashSet<>() : resolveSpeciesSet(speciesIds);
        existing.setSupervisedSpecies(resolved);

        User updated = userRepository.save(existing);
        LOGGER.info("Updated supervised species for user ID {} ({} species assigned)",
                updated.getUserId(), resolved.size());
        return updated;
    }

    /**
     * Updates the password of an existing user account after BCrypt hashing.
     *
     * @param userId      target user identifier
     * @param newPassword new plaintext password
     * @throws IllegalArgumentException if the user does not exist or password fails validation
     */
    public void changePassword(Integer userId, String newPassword) {
        User existing = getUserById(userId);
        if (newPassword == null || newPassword.isBlank()) {
            throw new IllegalArgumentException("New password must not be null or blank.");
        }
        if (newPassword.trim().length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalArgumentException(
                    "New password must be at least " + MIN_PASSWORD_LENGTH + " characters long.");
        }

        existing.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(existing);
        LOGGER.info("Password updated for user ID {} ('{}')", existing.getUserId(), existing.getLogin());
    }

    /**
     * Returns the list of species accessible to the specified user.
     * {@code ROLE_ADMIN} has global access to all species; caretakers and researchers
     * are restricted to their {@code supervisedSpecies}.
     *
     * @param userId unique user identifier
     * @return authorized list of {@link Species}
     */
    @Transactional(readOnly = true)
    public List<Species> getUserSpecies(Integer userId) {
        User user = getUserById(userId);
        if (ROLE_ADMIN.equals(user.getRole())) {
            return speciesRepository.findAll();
        }
        return new ArrayList<>(user.getSupervisedSpecies());
    }

    private void validateRole(String role) {
        if (role == null || !ALLOWED_ROLES.contains(role.trim())) {
            throw new IllegalArgumentException(
                    "Invalid role '" + role + "'. Allowed roles: " + ALLOWED_ROLES);
        }
    }

    private boolean isBcryptHash(String value) {
        return value.startsWith("$2a$") || value.startsWith("$2b$") || value.startsWith("$2y$");
    }

    private Set<Species> resolveSpeciesSet(List<Integer> speciesIds) {
        Set<Species> speciesSet = new HashSet<>();
        for (Integer speciesId : speciesIds) {
            if (speciesId == null || speciesId <= 0) {
                throw new IllegalArgumentException("Species ID must be a positive integer.");
            }
            Species species = speciesRepository.findById(speciesId)
                    .orElseThrow(() -> new IllegalArgumentException("Species not found with ID: " + speciesId));
            speciesSet.add(species);
        }
        return speciesSet;
    }
}