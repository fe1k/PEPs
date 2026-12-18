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
import peps.peps_back.domain.ObservationMeasurement;
import peps.peps_back.domain.Species;
import peps.peps_back.domain.User;
import peps.peps_back.dto.IngestMeasurementRequest;
import peps.peps_back.services.AuditService;
import peps.peps_back.services.IoTModuleService;
import peps.peps_back.services.ObservationMeasurementService;
import peps.peps_back.services.UserService;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.argThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Unit tests for {@link ObservationMeasurementController}.
 *
 * @author Franco Valdebenito
 * @version 1.0
 */
@ExtendWith(MockitoExtension.class)
class ObservationMeasurementControllerTest {

    @Mock
    private ObservationMeasurementService observationMeasurementService;

    @Mock
    private IoTModuleService ioTModuleService;

    @Mock
    private UserService userService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private ObservationMeasurementController observationMeasurementController;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    private Species saimiris;
    private Species dolphins;
    private IoTModule dolphinModule;
    private ObservationMeasurement sampleMeasurement;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        mockMvc = MockMvcBuilders.standaloneSetup(observationMeasurementController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .build();

        saimiris = new Species("Saimiris", "Saimiri habitat");
        saimiris.setSpeciesId(2);

        dolphins = new Species("Dolphins", "Dolphin lagoon");
        dolphins.setSpeciesId(3);

        dolphinModule = new IoTModule();
        dolphinModule.setModuleId(102);
        dolphinModule.setName("ESP32-Dolphin-Hydrophone");
        dolphinModule.setSpecies(dolphins);

        sampleMeasurement = new ObservationMeasurement();
        sampleMeasurement.setObservationId(900);
        sampleMeasurement.setRecordedAt(LocalDateTime.of(2026, 11, 30, 10, 0));
        sampleMeasurement.setDataSource(ObservationMeasurementService.SOURCE_EXTERNAL_API);
        sampleMeasurement.setMeasurementType("ACOUSTIC_WHISTLE_RATE");
        sampleMeasurement.setNumericValue(14.5);
        sampleMeasurement.setSpecies(dolphins);
        sampleMeasurement.setModule(dolphinModule);
    }

    @Test
    @DisplayName("POST /measurements from external/IoT source without JWT should ingest and return 201 Created")
    void ingestMeasurement_FromAutomatedSource_ShouldReturn201Created() throws Exception {
        IngestMeasurementRequest payload = new IngestMeasurementRequest(
                null,
                102,
                ObservationMeasurementService.SOURCE_EXTERNAL_API,
                "ACOUSTIC_WHISTLE_RATE",
                14.5,
                null,
                null,
                LocalDateTime.of(2026, 11, 30, 10, 0)
        );

        when(ioTModuleService.getModuleById(102)).thenReturn(dolphinModule);
        when(observationMeasurementService.ingestMeasurement(any(ObservationMeasurement.class)))
                .thenReturn(sampleMeasurement);

        mockMvc.perform(post("/measurements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.observationId", is(900)))
                .andExpect(jsonPath("$.speciesId", is(3)))
                .andExpect(jsonPath("$.speciesName", is("Dolphins")))
                .andExpect(jsonPath("$.dataSource", is(ObservationMeasurementService.SOURCE_EXTERNAL_API)))
                .andExpect(jsonPath("$.numericValue", is(14.5)));

        verify(observationMeasurementService).ingestMeasurement(
                argThat(m -> m != null
                        && ObservationMeasurementService.SOURCE_EXTERNAL_API.equals(m.getDataSource())));
        verify(auditService, never()).logEntityAction(any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("POST /measurements as authorized ROLE_SOIGNEUR should attach author, audit, and return 201")
    void ingestMeasurement_AsAuthorizedKeeper_ShouldAttachUserAndAudit() throws Exception {
        User keeper = new User("soigneur_saimiri", "hash", UserService.ROLE_SOIGNEUR);
        keeper.setUserId(2);

        ObservationMeasurement manualSaved = new ObservationMeasurement();
        manualSaved.setObservationId(901);
        manualSaved.setRecordedAt(LocalDateTime.of(2026, 11, 30, 10, 15));
        manualSaved.setDataSource(ObservationMeasurementService.SOURCE_MANUAL);
        manualSaved.setMeasurementType("BEHAVIOR_NOTE");
        manualSaved.setTextValue("Active foraging near canopy");
        manualSaved.setSpecies(saimiris);
        manualSaved.setUser(keeper);

        IngestMeasurementRequest payload = new IngestMeasurementRequest(
                2,
                null,
                null,
                "BEHAVIOR_NOTE",
                null,
                "Active foraging near canopy",
                null,
                null
        );

        when(userService.getUserSpecies(2)).thenReturn(List.of(saimiris));
        when(userService.getUserById(2)).thenReturn(keeper);
        when(observationMeasurementService.ingestMeasurement(any(ObservationMeasurement.class)))
                .thenReturn(manualSaved);

        mockMvc.perform(post("/measurements")
                        .requestAttr("userId", 2)
                        .requestAttr("role", UserService.ROLE_SOIGNEUR)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.observationId", is(901)))
                .andExpect(jsonPath("$.dataSource", is(ObservationMeasurementService.SOURCE_MANUAL)))
                .andExpect(jsonPath("$.userId", is(2)))
                .andExpect(jsonPath("$.userLogin", is("soigneur_saimiri")));

        verify(auditService).logEntityAction(
                eq(2),
                eq("INGEST_MEASUREMENT"),
                eq("ObservationMeasurement"),
                eq(901),
                any(String.class)
        );

        verify(observationMeasurementService).ingestMeasurement(
                argThat(m -> m != null
                        && ObservationMeasurementService.SOURCE_MANUAL.equals(m.getDataSource())));
    }

    @Test
    @DisplayName("POST /measurements as ROLE_CHERCHEUR should return 403 Forbidden")
    void ingestMeasurement_AsResearcher_ShouldReturn403Forbidden() throws Exception {
        IngestMeasurementRequest payload = new IngestMeasurementRequest(
                2, null, ObservationMeasurementService.SOURCE_MANUAL, "BEHAVIOR_NOTE", null, "Test", null, null);

        mockMvc.perform(post("/measurements")
                        .requestAttr("userId", 3)
                        .requestAttr("role", UserService.ROLE_CHERCHEUR)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));

        verify(observationMeasurementService, never()).ingestMeasurement(any());
    }

    @Test
    @DisplayName("GET /measurements?speciesId=3 as authorized researcher should return 200 OK")
    void getMeasurementsBySpecies_WhenAuthorized_ShouldReturnList() throws Exception {
        when(userService.getUserSpecies(3)).thenReturn(List.of(dolphins));
        when(observationMeasurementService.getMeasurementsBySpecies(3))
                .thenReturn(List.of(sampleMeasurement));

        mockMvc.perform(get("/measurements")
                        .param("speciesId", "3")
                        .requestAttr("userId", 3)
                        .requestAttr("role", UserService.ROLE_CHERCHEUR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].observationId", is(900)))
                .andExpect(jsonPath("$[0].measurementType", is("ACOUSTIC_WHISTLE_RATE")));
    }

    @Test
    @DisplayName("GET /measurements/species/3 when user only supervises Saimiris should return 403 Forbidden")
    void getMeasurementsBySpecies_WhenUnauthorized_ShouldReturn403Forbidden() throws Exception {
        when(userService.getUserSpecies(2)).thenReturn(List.of(saimiris));

        mockMvc.perform(get("/measurements/species/3")
                        .requestAttr("userId", 2)
                        .requestAttr("role", UserService.ROLE_SOIGNEUR))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));
    }
}