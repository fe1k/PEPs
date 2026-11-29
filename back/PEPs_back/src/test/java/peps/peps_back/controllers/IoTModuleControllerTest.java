package peps.peps_back.controllers;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.time.LocalDateTime;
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
import peps.peps_back.domain.Species;
import peps.peps_back.dto.UpdateModuleConfigRequest;
import peps.peps_back.services.AuditService;
import peps.peps_back.services.IoTModuleService;
import peps.peps_back.services.UserService;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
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
 * Unit tests for {@link IoTModuleController}.
 *
 * @author Franco Valdebenito
 * @version 1.0
 */
@ExtendWith(MockitoExtension.class)
class IoTModuleControllerTest {

    @Mock
    private IoTModuleService ioTModuleService;

    @Mock
    private UserService userService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private IoTModuleController ioTModuleController;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    private Species macaws;
    private Species dolphins;
    private IoTModule macawModule;
    private IoTModule dolphinModule;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        mockMvc = MockMvcBuilders.standaloneSetup(ioTModuleController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .build();

        macaws = new Species("Macaws", "Macaw enclosure");
        macaws.setSpeciesId(1);

        dolphins = new Species("Dolphins", "Dolphin lagoon");
        dolphins.setSpeciesId(3);

        Playlist morningPlaylist = new Playlist("Morning Forest", "SEQUENTIAL");
        morningPlaylist.setPlaylistId(10);

        macawModule = new IoTModule(
                "ESP32-Macaw-North", "192.168.1.50", "ONLINE", 65, "AUTOMATIC", macaws);
        macawModule.setModuleId(101);
        macawModule.setBatteryLevel(88);
        macawModule.setIsActive(true);
        macawModule.setLastSeenAt(LocalDateTime.of(2026, 11, 29, 14, 0));
        macawModule.setPlaylist(morningPlaylist);

        dolphinModule = new IoTModule(
                "ESP32-Dolphin-Pool1", "192.168.1.60", "OFFLINE", 40, "MANUAL", dolphins);
        dolphinModule.setModuleId(102);
        dolphinModule.setIsActive(true);
        dolphinModule.setLastSeenAt(LocalDateTime.of(2026, 11, 29, 12, 30));
    }

    @Test
    @DisplayName("GET /modules as ROLE_ADMIN should return all modules across all species")
    void getAllModules_AsAdmin_ShouldReturnAllModules() throws Exception {
        when(ioTModuleService.getAllModules()).thenReturn(List.of(macawModule, dolphinModule));

        mockMvc.perform(get("/modules")
                        .requestAttr("userId", 1)
                        .requestAttr("role", UserService.ROLE_ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].moduleId", is(101)))
                .andExpect(jsonPath("$[0].speciesName", is("Macaws")))
                .andExpect(jsonPath("$[0].playlistId", is(10)))
                .andExpect(jsonPath("$[0].playlistName", is("Morning Forest")))
                .andExpect(jsonPath("$[1].moduleId", is(102)))
                .andExpect(jsonPath("$[1].speciesName", is("Dolphins")))
                .andExpect(jsonPath("$[1].playlistId").value(nullValue()));
    }

    @Test
    @DisplayName("GET /modules as ROLE_SOIGNEUR should isolate results to supervised species only")
    void getAllModules_AsKeeper_ShouldReturnOnlySupervisedSpeciesModules() throws Exception {
        when(userService.getUserSpecies(2)).thenReturn(List.of(macaws));
        when(ioTModuleService.getAllModules()).thenReturn(List.of(macawModule, dolphinModule));

        mockMvc.perform(get("/modules")
                        .requestAttr("userId", 2)
                        .requestAttr("role", UserService.ROLE_SOIGNEUR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].moduleId", is(101)))
                .andExpect(jsonPath("$[0].speciesName", is("Macaws")));
    }

    @Test
    @DisplayName("GET /modules?speciesId=3 as Macaw keeper should return 403 Forbidden")
    void getAllModules_WhenFilteringUnauthorizedSpecies_ShouldReturn403Forbidden() throws Exception {
        when(userService.getUserSpecies(2)).thenReturn(List.of(macaws));
        when(ioTModuleService.getAllModules()).thenReturn(List.of(macawModule, dolphinModule));

        mockMvc.perform(get("/modules")
                        .param("speciesId", "3")
                        .requestAttr("userId", 2)
                        .requestAttr("role", UserService.ROLE_SOIGNEUR))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));
    }

    @Test
    @DisplayName("GET /modules without authentication should return 401 Unauthorized")
    void getAllModules_WhenUnauthenticated_ShouldReturn401Unauthorized() throws Exception {
        mockMvc.perform(get("/modules"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));
    }

    @Test
    @DisplayName("GET /modules/{id} for unauthorized species should return 403 Forbidden")
    void getModuleById_WhenSpeciesNotSupervised_ShouldReturn403Forbidden() throws Exception {
        when(ioTModuleService.getModuleById(102)).thenReturn(dolphinModule);
        when(userService.getUserSpecies(2)).thenReturn(List.of(macaws));

        mockMvc.perform(get("/modules/102")
                        .requestAttr("userId", 2)
                        .requestAttr("role", UserService.ROLE_CHERCHEUR))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));
    }

    @Test
    @DisplayName("PUT /modules/{id}/config as authorized ROLE_SOIGNEUR should update config and log audit")
    void updateConfiguration_AsAuthorizedKeeper_ShouldUpdateAndAudit() throws Exception {
        UpdateModuleConfigRequest configRequest = new UpdateModuleConfigRequest(75, "SCHEDULED");

        IoTModule updated = new IoTModule(
                "ESP32-Macaw-North", "192.168.1.50", "ONLINE", 75, "SCHEDULED", macaws);
        updated.setModuleId(101);
        updated.setIsActive(true);

        when(ioTModuleService.getModuleById(101)).thenReturn(macawModule);
        when(userService.getUserSpecies(2)).thenReturn(List.of(macaws));
        when(ioTModuleService.updateModuleConfig(101, 75, "SCHEDULED")).thenReturn(updated);

        mockMvc.perform(put("/modules/101/config")
                        .requestAttr("userId", 2)
                        .requestAttr("role", UserService.ROLE_SOIGNEUR)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(configRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.moduleId", is(101)))
                .andExpect(jsonPath("$.volume", is(75)))
                .andExpect(jsonPath("$.currentMode", is("SCHEDULED")));

        verify(auditService).logEntityAction(
                eq(2),
                eq("UPDATE_CONFIG"),
                eq("IoTModule"),
                eq(101),
                any(String.class)
        );
    }

    @Test
    @DisplayName("PUT /modules/{id}/config as ROLE_CHERCHEUR should return 403 Forbidden (read-only role)")
    void updateConfiguration_AsResearcher_ShouldReturn403Forbidden() throws Exception {
        UpdateModuleConfigRequest configRequest = new UpdateModuleConfigRequest(50, "MANUAL");

        mockMvc.perform(put("/modules/101/config")
                        .requestAttr("userId", 3)
                        .requestAttr("role", UserService.ROLE_CHERCHEUR)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(configRequest)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));

        verify(ioTModuleService, never()).updateModuleConfig(any(), any(), any());
    }

    @Test
    @DisplayName("PUT /modules/{id}/config as keeper of another species should return 403 Forbidden")
    void updateConfiguration_AsCrossSpeciesKeeper_ShouldReturn403Forbidden() throws Exception {
        UpdateModuleConfigRequest configRequest = new UpdateModuleConfigRequest(50, "MANUAL");
        when(ioTModuleService.getModuleById(102)).thenReturn(dolphinModule);
        when(userService.getUserSpecies(2)).thenReturn(List.of(macaws));

        mockMvc.perform(put("/modules/102/config")
                        .requestAttr("userId", 2)
                        .requestAttr("role", UserService.ROLE_SOIGNEUR)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(configRequest)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));

        verify(ioTModuleService, never()).updateModuleConfig(any(), any(), any());
    }

    @Test
    @DisplayName("POST /modules/{id}/heartbeat should register device heartbeat without JWT and return synced DTO")
    void registerHeartbeat_FromIoTDevice_ShouldReturn200WithSyncedConfig() throws Exception {
        doNothing().when(ioTModuleService).registerHeartbeat(101);
        when(ioTModuleService.getModuleById(101)).thenReturn(macawModule);

        mockMvc.perform(post("/modules/101/heartbeat"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.moduleId", is(101)))
                .andExpect(jsonPath("$.status", is("ONLINE")))
                .andExpect(jsonPath("$.volume", is(65)))
                .andExpect(jsonPath("$.currentMode", is("AUTOMATIC")))
                .andExpect(jsonPath("$.playlistId", is(10)));

        verify(ioTModuleService).registerHeartbeat(101);
    }
}