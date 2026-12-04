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
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import peps.peps_back.domain.Interaction;
import peps.peps_back.domain.Species;
import peps.peps_back.services.InteractionService;
import peps.peps_back.services.UserService;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Unit tests for {@link DailyStatsController}.
 *
 * @author Franco Valdebenito
 * @version 2.0
 */
@ExtendWith(MockitoExtension.class)
class DailyStatsControllerTest {

    @Mock
    private InteractionService interactionService;

    @Mock
    private UserService userService;

    @InjectMocks
    private DailyStatsController dailyStatsController;

    private MockMvc mockMvc;
    private Species macaws;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        mockMvc = MockMvcBuilders.standaloneSetup(dailyStatsController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .build();

        macaws = new Species("Macaws", "Macaw enclosure");
        macaws.setSpeciesId(1);
    }

    @Test
    @DisplayName("GET /daily-stats for single-day window should return 13 hourly buckets (8h..20h)")
    void getDailyStats_ForSingleDay_ShouldReturnHourlyBuckets() throws Exception {
        Interaction i1 = new Interaction();
        i1.setTriggeredAt(LocalDateTime.of(2026, 11, 30, 8, 15));

        Interaction i2 = new Interaction();
        i2.setTriggeredAt(LocalDateTime.of(2026, 11, 30, 8, 45));

        when(userService.getUserSpecies(3)).thenReturn(List.of(macaws));
        when(interactionService.getInteractionsBySpecies(1)).thenReturn(List.of(i1, i2));

        mockMvc.perform(get("/daily-stats")
                        .param("speciesId", "1")
                        .param("startDate", "2026-11-30T00:00:00")
                        .param("endDate", "2026-11-30T23:59:59")
                        .requestAttr("userId", 3)
                        .requestAttr("role", UserService.ROLE_CHERCHEUR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(13)))
                .andExpect(jsonPath("$[0].time", is("8h")))
                .andExpect(jsonPath("$[0].count", is(2)))
                .andExpect(jsonPath("$[1].time", is("9h")))
                .andExpect(jsonPath("$[1].count", is(0)));
    }

    @Test
    @DisplayName("GET /daily-stats for multi-day window should return daily buckets with zero-filled gaps")
    void getDailyStats_ForMultiDay_ShouldReturnDailyBuckets() throws Exception {
        Interaction day1 = new Interaction();
        day1.setTriggeredAt(LocalDateTime.of(2026, 11, 28, 14, 0));

        Interaction day3 = new Interaction();
        day3.setTriggeredAt(LocalDateTime.of(2026, 11, 30, 16, 0));

        when(userService.getUserSpecies(3)).thenReturn(List.of(macaws));
        when(interactionService.getInteractionsBySpecies(1)).thenReturn(List.of(day1, day3));

        mockMvc.perform(get("/daily-stats")
                        .param("speciesId", "1")
                        .param("startDate", "2026-11-28T00:00:00")
                        .param("endDate", "2026-11-30T23:59:59")
                        .requestAttr("userId", 3)
                        .requestAttr("role", UserService.ROLE_CHERCHEUR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].time", is("2026-11-28")))
                .andExpect(jsonPath("$[0].count", is(1)))
                .andExpect(jsonPath("$[1].time", is("2026-11-29")))
                .andExpect(jsonPath("$[1].count", is(0)))
                .andExpect(jsonPath("$[2].time", is("2026-11-30")))
                .andExpect(jsonPath("$[2].count", is(1)));
    }

    @Test
    @DisplayName("GET /daily-stats for unauthorized species should return 403 Forbidden")
    void getDailyStats_WhenUnauthorizedSpecies_ShouldReturn403Forbidden() throws Exception {
        when(userService.getUserSpecies(3)).thenReturn(List.of(macaws));

        mockMvc.perform(get("/daily-stats")
                        .param("speciesId", "3")
                        .requestAttr("userId", 3)
                        .requestAttr("role", UserService.ROLE_CHERCHEUR))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));
    }
}