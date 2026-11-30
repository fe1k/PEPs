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
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import peps.peps_back.domain.Interaction;
import peps.peps_back.domain.IoTModule;
import peps.peps_back.domain.Species;
import peps.peps_back.services.InteractionService;
import peps.peps_back.services.IoTModuleService;
import peps.peps_back.services.UserService;

import static org.hamcrest.Matchers.is;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Unit tests for {@link DashBoardController}.
 *
 * @author Franco Valdebenito
 * @version 2.0
 */
@ExtendWith(MockitoExtension.class)
class DashBoardControllerTest {

    @Mock
    private InteractionService interactionService;

    @Mock
    private IoTModuleService ioTModuleService;

    @Mock
    private UserService userService;

    @InjectMocks
    private DashBoardController dashBoardController;

    private MockMvc mockMvc;

    private Species macaws;
    private Species dolphins;
    private IoTModule macawModule;
    private IoTModule dolphinModule;
    private Interaction macawInteraction;
    private Interaction dolphinInteraction;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        mockMvc = MockMvcBuilders.standaloneSetup(dashBoardController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .build();

        macaws = new Species("Macaws", "Macaw enclosure");
        macaws.setSpeciesId(1);

        dolphins = new Species("Dolphins", "Dolphin lagoon");
        dolphins.setSpeciesId(3);

        macawModule = new IoTModule(
                "ESP32-Macaw-1", "192.168.1.50", "ONLINE", 70, "AUTOMATIC", macaws);
        macawModule.setModuleId(101);
        macawModule.setIsActive(true);

        dolphinModule = new IoTModule(
                "ESP32-Dolphin-1", "192.168.1.60", "ONLINE", 60, "AUTOMATIC", dolphins);
        dolphinModule.setModuleId(102);
        dolphinModule.setIsActive(true);

        macawInteraction = new Interaction();
        macawInteraction.setInteractionId(1);
        macawInteraction.setTriggeredAt(LocalDateTime.of(2026, 11, 30, 10, 30, 0));
        macawInteraction.setModule(macawModule);

        dolphinInteraction = new Interaction();
        dolphinInteraction.setInteractionId(2);
        dolphinInteraction.setTriggeredAt(LocalDateTime.of(2026, 11, 30, 11, 45, 0));
        dolphinInteraction.setModule(dolphinModule);
    }

    @Test
    @DisplayName("GET /dashboard as ROLE_ADMIN without speciesId should aggregate global KPIs")
    void getDashboardStats_AsAdminGlobal_ShouldReturnAllMetrics() throws Exception {
        when(interactionService.getInteractions(0, 10000))
                .thenReturn(new PageImpl<>(List.of(macawInteraction, dolphinInteraction)));
        when(ioTModuleService.getAllModules()).thenReturn(List.of(macawModule, dolphinModule));

        mockMvc.perform(get("/dashboard")
                        .requestAttr("userId", 1)
                        .requestAttr("role", UserService.ROLE_ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalInteractions", is(2)))
                .andExpect(jsonPath("$.activeModules", is(2)))
                .andExpect(jsonPath("$.lastInteraction", is("2026-11-30 11:45:00")));
    }

    @Test
    @DisplayName("GET /dashboard as Macaw keeper without speciesId should isolate to Macaws only")
    void getDashboardStats_AsKeeperWithoutFilter_ShouldIsolateToSupervisedSpecies() throws Exception {
        when(userService.getUserSpecies(2)).thenReturn(List.of(macaws));
        when(interactionService.getInteractionsBySpecies(1)).thenReturn(List.of(macawInteraction));
        when(ioTModuleService.getAllModules()).thenReturn(List.of(macawModule, dolphinModule));

        mockMvc.perform(get("/dashboard")
                        .requestAttr("userId", 2)
                        .requestAttr("role", UserService.ROLE_SOIGNEUR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalInteractions", is(1)))
                .andExpect(jsonPath("$.activeModules", is(1)))
                .andExpect(jsonPath("$.lastInteraction", is("2026-11-30 10:30:00")));
    }

    @Test
    @DisplayName("GET /dashboard?speciesId=3 as Macaw keeper should return 403 Forbidden")
    void getDashboardStats_WhenRequestingUnauthorizedSpecies_ShouldReturn403Forbidden() throws Exception {
        when(userService.getUserSpecies(2)).thenReturn(List.of(macaws));

        mockMvc.perform(get("/dashboard")
                        .param("speciesId", "3")
                        .requestAttr("userId", 2)
                        .requestAttr("role", UserService.ROLE_SOIGNEUR))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));
    }
}