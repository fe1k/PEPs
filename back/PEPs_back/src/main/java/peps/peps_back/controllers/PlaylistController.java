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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import peps.peps_back.domain.IoTModule;
import peps.peps_back.domain.Playlist;
import peps.peps_back.domain.PlaylistSound;
import peps.peps_back.domain.Species;
import peps.peps_back.dto.AddSoundToPlaylistRequest;
import peps.peps_back.dto.CreatePlaylistRequest;
import peps.peps_back.dto.IoTModuleDTO;
import peps.peps_back.dto.PlaylistDTO;
import peps.peps_back.services.AuditService;
import peps.peps_back.services.IoTModuleService;
import peps.peps_back.services.PlaylistService;
import peps.peps_back.services.UserService;

/**
 * REST controller for audio playlists ({@code /playlists}), sequential track ordering,
 * and playlist assignment to IoT enclosure modules with multi-species isolation.
 *
 * @author Franco Valdebenito
 * @version 1.0
 */
@RestController
@RequestMapping("/playlists")
public class PlaylistController {

    private static final Logger LOGGER = LoggerFactory.getLogger(PlaylistController.class);

    private final PlaylistService playlistService;
    private final IoTModuleService ioTModuleService;
    private final UserService userService;
    private final AuditService auditService;

    /**
     * Constructor for dependency injection.
     *
     * @param playlistService  service managing playlists and track ordering
     * @param ioTModuleService service resolving target IoT modules
     * @param userService      service verifying multi-species access
     * @param auditService     service recording playlist changes
     */
    @Autowired
    public PlaylistController(
            PlaylistService playlistService,
            IoTModuleService ioTModuleService,
            UserService userService,
            AuditService auditService) {
        this.playlistService = playlistService;
        this.ioTModuleService = ioTModuleService;
        this.userService = userService;
        this.auditService = auditService;
    }

    /**
     * Lists all playlists configured in the system.
     *
     * @param request current HTTP request carrying JWT security attributes
     * @return {@code 200 OK} with list of {@link PlaylistDTO}
     */
    @GetMapping
    public ResponseEntity<List<PlaylistDTO>> getAllPlaylists(HttpServletRequest request) {
        requireAuthenticatedUser(request);
        List<PlaylistDTO> playlists = playlistService.getAllPlaylists().stream()
                .map(PlaylistDTO::fromEntity)
                .collect(Collectors.toList());
        return ResponseEntity.ok(playlists);
    }

    /**
     * Retrieves a single playlist along with its ordered track list.
     *
     * @param id      playlist identifier
     * @param request current HTTP request carrying JWT security attributes
     * @return {@code 200 OK} with {@link PlaylistDTO} including ordered {@code sounds}
     */
    @GetMapping("/{id}")
    public ResponseEntity<PlaylistDTO> getPlaylistById(
            @PathVariable("id") Integer id,
            HttpServletRequest request) {
        requireAuthenticatedUser(request);
        Playlist playlist = playlistService.getPlaylistById(id);
        List<PlaylistSound> tracks = playlistService.getPlaylistSounds(id);
        return ResponseEntity.ok(PlaylistDTO.fromEntity(playlist, tracks));
    }

    /**
     * Creates a new audio playlist.
     *
     * @param createRequest inbound playlist creation payload
     * @param request       current HTTP request carrying JWT security attributes
     * @return {@code 201 Created} with created {@link PlaylistDTO}
     */
    @PostMapping
    public ResponseEntity<PlaylistDTO> createPlaylist(
            @RequestBody CreatePlaylistRequest createRequest,
            HttpServletRequest request) {
        AuthenticatedActor actor = requireEditorRole(request);
        if (createRequest == null) {
            throw new IllegalArgumentException("Playlist creation payload must not be null.");
        }

        Playlist created = (createRequest.getPlaybackMode() != null
                && !createRequest.getPlaybackMode().isBlank())
                ? playlistService.createPlaylist(
                createRequest.getName(), createRequest.getPlaybackMode())
                : playlistService.createPlaylist(createRequest.getName());

        auditService.logEntityAction(
                actor.userId,
                "CREATE",
                "Playlist",
                created.getPlaylistId(),
                "Created playlist '" + created.getName() + "' (mode=" + created.getPlaybackMode() + ")"
        );

        LOGGER.info("User {} created playlist '{}' (ID: {})",
                actor.userId, created.getName(), created.getPlaylistId());
        return ResponseEntity.status(HttpStatus.CREATED).body(PlaylistDTO.fromEntity(created));
    }

    /**
     * Appends an existing sound to the end of a playlist.
     *
     * @param id         target playlist identifier
     * @param addRequest inbound payload containing {@code soundId}
     * @param request    current HTTP request carrying JWT security attributes
     * @return {@code 200 OK} with updated {@link PlaylistDTO} and ordered tracks
     */
    @PostMapping("/{id}/sounds")
    public ResponseEntity<PlaylistDTO> addSoundToPlaylist(
            @PathVariable("id") Integer id,
            @RequestBody AddSoundToPlaylistRequest addRequest,
            HttpServletRequest request) {
        AuthenticatedActor actor = requireEditorRole(request);
        if (addRequest == null || addRequest.getSoundId() == null) {
            throw new IllegalArgumentException("Sound ID must not be null.");
        }

        playlistService.addSoundToPlaylist(id, addRequest.getSoundId());
        Playlist playlist = playlistService.getPlaylistById(id);
        List<PlaylistSound> tracks = playlistService.getPlaylistSounds(id);

        auditService.logEntityAction(
                actor.userId,
                "ADD_SOUND",
                "Playlist",
                id,
                "Added sound ID " + addRequest.getSoundId() + " to playlist '" + playlist.getName() + "'"
        );

        return ResponseEntity.ok(PlaylistDTO.fromEntity(playlist, tracks));
    }

    /**
     * Assigns a playlist to a target IoT module after verifying species access (ENF09).
     *
     * @param playlistId target playlist identifier
     * @param moduleId   target IoT module identifier
     * @param request    current HTTP request carrying JWT security attributes
     * @return {@code 200 OK} with updated {@link IoTModuleDTO}
     */
    @PutMapping("/{playlistId}/modules/{moduleId}")
    public ResponseEntity<IoTModuleDTO> assignPlaylistToModule(
            @PathVariable("playlistId") Integer playlistId,
            @PathVariable("moduleId") Integer moduleId,
            HttpServletRequest request) {
        AuthenticatedActor actor = requireEditorRole(request);

        IoTModule targetModule = ioTModuleService.getModuleById(moduleId);
        verifySpeciesAccess(actor, targetModule);

        playlistService.assignPlaylistToModule(moduleId, playlistId);
        IoTModule updatedModule = ioTModuleService.getModuleById(moduleId);

        auditService.logEntityAction(
                actor.userId,
                "ASSIGN_PLAYLIST",
                "IoTModule",
                moduleId,
                "Assigned playlist ID " + playlistId + " to module '" + targetModule.getName() + "'"
        );

        LOGGER.info("User {} assigned playlist {} to module {}", actor.userId, playlistId, moduleId);
        return ResponseEntity.ok(IoTModuleDTO.fromEntity(updatedModule));
    }

    private AuthenticatedActor requireAuthenticatedUser(HttpServletRequest request) {
        Object userIdAttr = request.getAttribute("userId");
        Object roleAttr = request.getAttribute("role");
        if (!(userIdAttr instanceof Number) || roleAttr == null) {
            throw new InsufficientAuthenticationException("Authentication required to access playlists.");
        }
        return new AuthenticatedActor(((Number) userIdAttr).intValue(), roleAttr.toString());
    }

    private AuthenticatedActor requireEditorRole(HttpServletRequest request) {
        AuthenticatedActor actor = requireAuthenticatedUser(request);
        if (!UserService.ROLE_ADMIN.equals(actor.role)
                && !UserService.ROLE_SOIGNEUR.equals(actor.role)) {
            throw new AccessDeniedException(
                    "Access denied: administrator or caretaker privileges required.");
        }
        return actor;
    }

    private void verifySpeciesAccess(AuthenticatedActor actor, IoTModule module) {
        if (UserService.ROLE_ADMIN.equals(actor.role)) {
            return;
        }
        Integer moduleSpeciesId = (module.getSpecies() != null)
                ? module.getSpecies().getSpeciesId()
                : null;
        Set<Integer> allowedSpeciesIds = userService.getUserSpecies(actor.userId).stream()
                .map(Species::getSpeciesId)
                .collect(Collectors.toSet());
        if (moduleSpeciesId == null || !allowedSpeciesIds.contains(moduleSpeciesId)) {
            throw new AccessDeniedException(
                    "Access denied: user is not authorized for module ID " + module.getModuleId());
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