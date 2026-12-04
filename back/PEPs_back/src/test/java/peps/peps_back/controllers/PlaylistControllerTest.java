package peps.peps_back.controllers;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import peps.peps_back.domain.IoTModule;
import peps.peps_back.domain.Playlist;
import peps.peps_back.domain.PlaylistSound;
import peps.peps_back.domain.Sound;
import peps.peps_back.domain.Species;
import peps.peps_back.dto.AddSoundToPlaylistRequest;
import peps.peps_back.dto.CreatePlaylistRequest;
import peps.peps_back.services.AuditService;
import peps.peps_back.services.IoTModuleService;
import peps.peps_back.services.PlaylistService;
import peps.peps_back.services.UserService;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Unit tests for {@link PlaylistController}.
 *
 * @author Franco Valdebenito
 * @version 1.0
 */
@ExtendWith(MockitoExtension.class)
class PlaylistControllerTest {

    @Mock
    private PlaylistService playlistService;

    @Mock
    private IoTModuleService ioTModuleService;

    @Mock
    private UserService userService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private PlaylistController playlistController;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    private Species macaws;
    private Species dolphins;
    private Playlist morningPlaylist;
    private PlaylistSound track1;
    private IoTModule macawModule;
    private IoTModule dolphinModule;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        mockMvc = MockMvcBuilders.standaloneSetup(playlistController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .build();

        macaws = new Species("Macaws", "Macaw enclosure");
        macaws.setSpeciesId(1);

        dolphins = new Species("Dolphins", "Dolphin lagoon");
        dolphins.setSpeciesId(3);

        Sound dawnSound = new Sound();
        dawnSound.setSoundId(10);
        dawnSound.setName("Dawn Chorus");
        dawnSound.setSoundType("AMBIENT");
        dawnSound.setExtension("wav");
        dawnSound.setMinioKey("ambient/dawn.wav");

        morningPlaylist = new Playlist();
        morningPlaylist.setPlaylistId(5);
        morningPlaylist.setName("Morning Enrichment");
        morningPlaylist.setPlaybackMode("SEQUENTIAL");

        track1 = new PlaylistSound();
        track1.setPlaylistSoundId(100);
        track1.setPlaylist(morningPlaylist);
        track1.setSound(dawnSound);
        track1.setPlayOrder(1);

        macawModule = new IoTModule();
        macawModule.setModuleId(101);
        macawModule.setName("ESP32-Macaw-1");
        macawModule.setSpecies(macaws);

        dolphinModule = new IoTModule();
        dolphinModule.setModuleId(102);
        dolphinModule.setName("ESP32-Dolphin-1");
        dolphinModule.setSpecies(dolphins);
    }

    @Test
    @DisplayName("GET /playlists as authenticated user should return 200 OK")
    void getAllPlaylists_WhenAuthenticated_ShouldReturnList() throws Exception {
        when(playlistService.getAllPlaylists()).thenReturn(List.of(morningPlaylist));

        mockMvc.perform(get("/playlists")
                        .requestAttr("userId", 3)
                        .requestAttr("role", UserService.ROLE_CHERCHEUR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].playlistId", is(5)))
                .andExpect(jsonPath("$[0].name", is("Morning Enrichment")));
    }

    @Test
    @DisplayName("GET /playlists/{id} should return playlist with ordered track entries")
    void getPlaylistById_ShouldReturnPlaylistWithSounds() throws Exception {
        when(playlistService.getPlaylistById(5)).thenReturn(morningPlaylist);
        when(playlistService.getPlaylistSounds(5)).thenReturn(List.of(track1));

        mockMvc.perform(get("/playlists/5")
                        .requestAttr("userId", 3)
                        .requestAttr("role", UserService.ROLE_CHERCHEUR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.playlistId", is(5)))
                .andExpect(jsonPath("$.sounds", hasSize(1)))
                .andExpect(jsonPath("$.sounds[0].playOrder", is(1)))
                .andExpect(jsonPath("$.sounds[0].sound.name", is("Dawn Chorus")));
    }

    @Test
    @DisplayName("POST /playlists as ROLE_SOIGNEUR should create playlist and return 201 Created")
    void createPlaylist_AsCaretaker_ShouldReturn201CreatedAndAudit() throws Exception {
        CreatePlaylistRequest requestPayload = new CreatePlaylistRequest("Afternoon Jungle", "RANDOM");

        Playlist created = new Playlist();
        created.setPlaylistId(6);
        created.setName("Afternoon Jungle");
        created.setPlaybackMode("RANDOM");

        when(playlistService.createPlaylist("Afternoon Jungle", "RANDOM")).thenReturn(created);

        mockMvc.perform(post("/playlists")
                        .requestAttr("userId", 2)
                        .requestAttr("role", UserService.ROLE_SOIGNEUR)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(requestPayload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.playlistId", is(6)))
                .andExpect(jsonPath("$.playbackMode", is("RANDOM")));

        verify(auditService).logEntityAction(
                eq(2),
                eq("CREATE"),
                eq("Playlist"),
                eq(6),
                any(String.class)
        );
    }

    @Test
    @DisplayName("POST /playlists as ROLE_CHERCHEUR should return 403 Forbidden")
    void createPlaylist_AsResearcher_ShouldReturn403Forbidden() throws Exception {
        CreatePlaylistRequest requestPayload = new CreatePlaylistRequest("Blocked", "SEQUENTIAL");

        mockMvc.perform(post("/playlists")
                        .requestAttr("userId", 3)
                        .requestAttr("role", UserService.ROLE_CHERCHEUR)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(requestPayload)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));

        verify(playlistService, never()).createPlaylist(any(), any());
    }

    @Test
    @DisplayName("POST /playlists/{id}/sounds should append track and return updated playlist")
    void addSoundToPlaylist_AsCaretaker_ShouldReturnUpdatedPlaylist() throws Exception {
        AddSoundToPlaylistRequest addRequest = new AddSoundToPlaylistRequest(10);

        doNothing().when(playlistService).addSoundToPlaylist(5, 10);
        when(playlistService.getPlaylistById(5)).thenReturn(morningPlaylist);
        when(playlistService.getPlaylistSounds(5)).thenReturn(List.of(track1));

        mockMvc.perform(post("/playlists/5/sounds")
                        .requestAttr("userId", 2)
                        .requestAttr("role", UserService.ROLE_SOIGNEUR)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(addRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.playlistId", is(5)))
                .andExpect(jsonPath("$.sounds", hasSize(1)));

        verify(auditService).logEntityAction(
                eq(2),
                eq("ADD_SOUND"),
                eq("Playlist"),
                eq(5),
                any(String.class)
        );
    }

    @Test
    @DisplayName("PUT /playlists/{playlistId}/modules/{moduleId} as authorized keeper should assign playlist")
    void assignPlaylistToModule_AsAuthorizedKeeper_ShouldAssignAndAudit() throws Exception {
        IoTModule updatedMacawModule = new IoTModule();
        updatedMacawModule.setModuleId(101);
        updatedMacawModule.setName("ESP32-Macaw-1");
        updatedMacawModule.setSpecies(macaws);
        updatedMacawModule.setPlaylist(morningPlaylist);

        when(ioTModuleService.getModuleById(101)).thenReturn(macawModule, updatedMacawModule);
        when(userService.getUserSpecies(2)).thenReturn(List.of(macaws));
        doNothing().when(playlistService).assignPlaylistToModule(101, 5);

        mockMvc.perform(put("/playlists/5/modules/101")
                        .requestAttr("userId", 2)
                        .requestAttr("role", UserService.ROLE_SOIGNEUR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.moduleId", is(101)))
                .andExpect(jsonPath("$.playlistId", is(5)))
                .andExpect(jsonPath("$.playlistName", is("Morning Enrichment")));

        verify(auditService).logEntityAction(
                eq(2),
                eq("ASSIGN_PLAYLIST"),
                eq("IoTModule"),
                eq(101),
                any(String.class)
        );
    }

    @Test
    @DisplayName("PUT /playlists/{playlistId}/modules/{moduleId} for unauthorized species should return 403 Forbidden")
    void assignPlaylistToModule_AsCrossSpeciesKeeper_ShouldReturn403Forbidden() throws Exception {
        when(ioTModuleService.getModuleById(102)).thenReturn(dolphinModule);
        when(userService.getUserSpecies(2)).thenReturn(List.of(macaws));

        mockMvc.perform(put("/playlists/5/modules/102")
                        .requestAttr("userId", 2)
                        .requestAttr("role", UserService.ROLE_SOIGNEUR))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));

        verify(playlistService, never()).assignPlaylistToModule(any(), any());
    }
}