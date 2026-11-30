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
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import peps.peps_back.domain.Interaction;
import peps.peps_back.domain.IoTModule;
import peps.peps_back.domain.Sound;
import peps.peps_back.domain.Species;
import peps.peps_back.dto.RecordInteractionRequest;
import peps.peps_back.services.AuditService;
import peps.peps_back.services.InteractionService;
import peps.peps_back.services.IoTModuleService;
import peps.peps_back.services.UserService;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Unit tests for {@link InteractionController}.
 *
 * @author Franco Valdebenito
 * @version 1.0
 */
@ExtendWith(MockitoExtension.class)
class InteractionControllerTest {

    @Mock
    private InteractionService interactionService;

    @Mock
    private IoTModuleService ioTModuleService;

    @Mock
    private UserService userService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private InteractionController interactionController;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    private Species macaws;
    private Species dolphins;
    private IoTModule macawModule;
    private IoTModule dolphinModule;
    private Interaction macawInteraction;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        mockMvc = MockMvcBuilders.standaloneSetup(interactionController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .build();

        macaws = new Species("Macaws", "Macaw enclosure");
        macaws.setSpeciesId(1);

        dolphins = new Species("Dolphins", "Dolphin lagoon");
        dolphins.setSpeciesId(3);

        macawModule = new IoTModule();
        macawModule.setModuleId(101);
        macawModule.setName("ESP32-Macaw-North");
        macawModule.setSpecies(macaws);

        dolphinModule = new IoTModule();
        dolphinModule.setModuleId(102);
        dolphinModule.setName("ESP32-Dolphin-Pool");
        dolphinModule.setSpecies(dolphins);

        Sound callSound = new Sound();
        callSound.setSoundId(10);
        callSound.setName("Macaw Greeting");

        macawInteraction = new Interaction();
        macawInteraction.setInteractionId(500);
        macawInteraction.setInteractionType("BEAK_PULL");
        macawInteraction.setTriggeredAt(LocalDateTime.of(2026, 11, 30, 9, 15));
        macawInteraction.setModule(macawModule);
        macawInteraction.setSound(callSound);
    }

    @Test
    @DisplayName("GET /interactions as ROLE_ADMIN should return paginated global interactions")
    void getInteractions_AsAdmin_ShouldReturnPagedResult() throws Exception {
        when(interactionService.getInteractions(0, 10))
                .thenReturn(new PageImpl<>(List.of(macawInteraction), PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/interactions")
                        .param("page", "0")
                        .param("size", "10")
                        .requestAttr("userId", 1)
                        .requestAttr("role", UserService.ROLE_ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].interactionId", is(500)))
                .andExpect(jsonPath("$.content[0].speciesName", is("Macaws")))
                .andExpect(jsonPath("$.content[0].soundName", is("Macaw Greeting")))
                .andExpect(jsonPath("$.totalElements", is(1)));
    }

    @Test
    @DisplayName("GET /interactions as ROLE_CHERCHEUR should isolate results to supervised species")
    void getInteractions_AsResearcher_ShouldIsolateBySupervisedSpecies() throws Exception {
        when(userService.getUserSpecies(3)).thenReturn(List.of(macaws));
        when(interactionService.getInteractionsBySpecies(1)).thenReturn(List.of(macawInteraction));

        mockMvc.perform(get("/interactions")
                        .param("page", "0")
                        .param("size", "10")
                        .requestAttr("userId", 3)
                        .requestAttr("role", UserService.ROLE_CHERCHEUR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].interactionType", is("BEAK_PULL")));
    }

    @Test
    @DisplayName("GET /interactions/species/{id} for unauthorized species should return 403 Forbidden")
    void getInteractionsBySpecies_WhenUnauthorized_ShouldReturn403Forbidden() throws Exception {
        when(userService.getUserSpecies(2)).thenReturn(List.of(macaws));

        mockMvc.perform(get("/interactions/species/3")
                        .requestAttr("userId", 2)
                        .requestAttr("role", UserService.ROLE_SOIGNEUR))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));
    }

    @Test
    @DisplayName("GET /interactions/module/{id} with start and end should filter by period")
    void getInteractionsByModuleAndPeriod_WhenAuthorized_ShouldReturnFilteredList() throws Exception {
        LocalDateTime start = LocalDateTime.of(2026, 11, 30, 8, 0);
        LocalDateTime end = LocalDateTime.of(2026, 11, 30, 12, 0);

        when(ioTModuleService.getModuleById(101)).thenReturn(macawModule);
        when(userService.getUserSpecies(2)).thenReturn(List.of(macaws));
        when(interactionService.getInteractionsByModuleAndPeriod(101, start, end))
                .thenReturn(List.of(macawInteraction));

        mockMvc.perform(get("/interactions/module/101")
                        .param("start", "2026-11-30T08:00:00")
                        .param("end", "2026-11-30T12:00:00")
                        .requestAttr("userId", 2)
                        .requestAttr("role", UserService.ROLE_SOIGNEUR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].moduleId", is(101)));
    }

    @Test
    @DisplayName("POST /interactions from ESP32 device without JWT should record trigger and return 201 Created")
    void recordInteraction_FromIoTDevice_ShouldReturn201Created() throws Exception {
        RecordInteractionRequest payload = new RecordInteractionRequest(101, 10, "BEAK_PULL");
        when(interactionService.processIoTTrigger(101, 10, "BEAK_PULL")).thenReturn(macawInteraction);

        mockMvc.perform(post("/interactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.interactionId", is(500)))
                .andExpect(jsonPath("$.interactionType", is("BEAK_PULL")))
                .andExpect(jsonPath("$.moduleId", is(101)));

        verify(auditService, never()).logEntityAction(any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("POST /interactions as ROLE_CHERCHEUR should return 403 Forbidden")
    void recordInteraction_AsResearcher_ShouldReturn403Forbidden() throws Exception {
        RecordInteractionRequest payload = new RecordInteractionRequest(101, 10, "BEAK_PULL");

        mockMvc.perform(post("/interactions")
                        .requestAttr("userId", 3)
                        .requestAttr("role", UserService.ROLE_CHERCHEUR)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));

        verify(interactionService, never()).processIoTTrigger(any(), any(), any());
    }

    @Test
    @DisplayName("POST /interactions as keeper of another species should return 403 Forbidden")
    void recordInteraction_AsCrossSpeciesKeeper_ShouldReturn403Forbidden() throws Exception {
        RecordInteractionRequest payload = new RecordInteractionRequest(102, null, "PROXIMITY");
        when(ioTModuleService.getModuleById(102)).thenReturn(dolphinModule);
        when(userService.getUserSpecies(2)).thenReturn(List.of(macaws));

        mockMvc.perform(post("/interactions")
                        .requestAttr("userId", 2)
                        .requestAttr("role", UserService.ROLE_SOIGNEUR)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));
    }
}