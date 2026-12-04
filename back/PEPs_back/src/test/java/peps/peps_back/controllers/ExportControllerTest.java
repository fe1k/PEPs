package peps.peps_back.controllers;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.converter.ByteArrayHttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import peps.peps_back.domain.Species;
import peps.peps_back.services.AuditService;
import peps.peps_back.services.ExportService;
import peps.peps_back.services.UserService;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Unit tests for {@link ExportController}.
 *
 * @author Franco Valdebenito
 * @version 1.0
 */
@ExtendWith(MockitoExtension.class)
class ExportControllerTest {

    @Mock
    private ExportService exportService;

    @Mock
    private UserService userService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private ExportController exportController;

    private MockMvc mockMvc;
    private Species macaws;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        mockMvc = MockMvcBuilders.standaloneSetup(exportController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(
                        new ByteArrayHttpMessageConverter(),
                        new MappingJackson2HttpMessageConverter(objectMapper))
                .build();

        macaws = new Species("Macaws", "Macaw enclosure");
        macaws.setSpeciesId(1);
    }

    @Test
    @DisplayName("GET /exports/csv as authorized ROLE_CHERCHEUR should return CSV attachment and audit")
    void exportCsvReport_AsAuthorizedResearcher_ShouldReturnCsvAttachment() throws Exception {
        LocalDateTime start = LocalDateTime.of(2026, 11, 1, 0, 0);
        LocalDateTime end = LocalDateTime.of(2026, 11, 30, 23, 59);
        byte[] csvPayload = "timestamp,category,type,value\n2026-11-15T10:00,INTERACTION,BEAK_PULL,\n"
                .getBytes(StandardCharsets.UTF_8);

        when(userService.getUserSpecies(3)).thenReturn(List.of(macaws));
        when(exportService.exportCsvReport(1, start, end)).thenReturn(csvPayload);

        mockMvc.perform(get("/exports/csv")
                        .param("speciesId", "1")
                        .param("start", "2026-11-01T00:00:00")
                        .param("end", "2026-11-30T23:59:00")
                        .requestAttr("userId", 3)
                        .requestAttr("role", UserService.ROLE_CHERCHEUR))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("text/csv")))
                .andExpect(header().string("Content-Disposition",
                        containsString("attachment; filename=\"peps_report_species_1_")))
                .andExpect(content().bytes(csvPayload));

        verify(auditService).logEntityAction(
                eq(3),
                eq("EXPORT_CSV"),
                eq("Species"),
                eq(1),
                any(String.class)
        );
    }

    @Test
    @DisplayName("GET /exports/csv as ROLE_ADMIN should bypass species lookup and export globally")
    void exportCsvReport_AsAdmin_ShouldExportAnySpecies() throws Exception {
        LocalDateTime start = LocalDateTime.of(2026, 11, 1, 0, 0);
        LocalDateTime end = LocalDateTime.of(2026, 11, 30, 0, 0);
        byte[] csvPayload = "header\n".getBytes(StandardCharsets.UTF_8);

        when(exportService.exportCsvReport(3, start, end)).thenReturn(csvPayload);

        mockMvc.perform(get("/exports/csv")
                        .param("speciesId", "3")
                        .param("start", "2026-11-01T00:00:00")
                        .param("end", "2026-11-30T00:00:00")
                        .requestAttr("userId", 1)
                        .requestAttr("role", UserService.ROLE_ADMIN))
                .andExpect(status().isOk())
                .andExpect(content().bytes(csvPayload));

        verify(userService, never()).getUserSpecies(any());
    }

    @Test
    @DisplayName("GET /exports/csv for unauthorized species should return 403 Forbidden")
    void exportCsvReport_WhenSpeciesUnauthorized_ShouldReturn403Forbidden() throws Exception {
        when(userService.getUserSpecies(3)).thenReturn(List.of(macaws));

        mockMvc.perform(get("/exports/csv")
                        .param("speciesId", "3")
                        .param("start", "2026-11-01T00:00:00")
                        .param("end", "2026-11-30T00:00:00")
                        .requestAttr("userId", 3)
                        .requestAttr("role", UserService.ROLE_CHERCHEUR))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));

        verify(exportService, never()).exportCsvReport(any(), any(), any());
    }

    @Test
    @DisplayName("GET /exports/csv with end before start should return 400 Bad Request")
    void exportCsvReport_WithInvalidDateRange_ShouldReturn400BadRequest() throws Exception {
        mockMvc.perform(get("/exports/csv")
                        .param("speciesId", "1")
                        .param("start", "2026-11-30T00:00:00")
                        .param("end", "2026-11-01T00:00:00")
                        .requestAttr("userId", 1)
                        .requestAttr("role", UserService.ROLE_ADMIN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        verify(exportService, never()).exportCsvReport(any(), any(), any());
    }

    @Test
    @DisplayName("GET /exports/csv without authentication should return 401 Unauthorized")
    void exportCsvReport_WhenUnauthenticated_ShouldReturn401Unauthorized() throws Exception {
        mockMvc.perform(get("/exports/csv")
                        .param("speciesId", "1")
                        .param("start", "2026-11-01T00:00:00")
                        .param("end", "2026-11-30T00:00:00"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));
    }
}