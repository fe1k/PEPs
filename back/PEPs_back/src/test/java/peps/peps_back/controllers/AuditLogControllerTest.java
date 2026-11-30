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
import peps.peps_back.domain.AuditLog;
import peps.peps_back.domain.User;
import peps.peps_back.services.AuditService;
import peps.peps_back.services.UserService;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Unit tests for {@link AuditLogController}.
 *
 * @author Franco Valdebenito
 * @version 1.0
 */
@ExtendWith(MockitoExtension.class)
class AuditLogControllerTest {

    @Mock
    private AuditService auditService;

    @InjectMocks
    private AuditLogController auditLogController;

    private MockMvc mockMvc;
    private AuditLog userLog;
    private AuditLog systemLog;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        mockMvc = MockMvcBuilders.standaloneSetup(auditLogController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .build();

        User keeper = new User("soigneur_ara", "hash", UserService.ROLE_SOIGNEUR);
        keeper.setUserId(2);

        userLog = new AuditLog();
        userLog.setLogId(10);
        userLog.setAction("UPDATE_CONFIG");
        userLog.setEntityType("IoTModule");
        userLog.setEntityId(101);
        userLog.setDetails("Updated volume to 75");
        userLog.setLoggedAt(LocalDateTime.of(2026, 11, 30, 11, 0));
        userLog.setUser(keeper);

        systemLog = new AuditLog();
        systemLog.setLogId(11);
        systemLog.setAction("LOGIN_FAILED");
        systemLog.setDetails("Failed login attempt for 'unknown'");
        systemLog.setLoggedAt(LocalDateTime.of(2026, 11, 30, 11, 5));
        systemLog.setUser(null);
    }

    @Test
    @DisplayName("GET /audit-logs as ROLE_ADMIN without filter should return all user and system logs")
    void getAuditLogs_AsAdminWithoutFilter_ShouldReturnAllLogs() throws Exception {
        when(auditService.getAuditLogs(null)).thenReturn(List.of(userLog, systemLog));

        mockMvc.perform(get("/audit-logs")
                        .requestAttr("userId", 1)
                        .requestAttr("role", UserService.ROLE_ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].logId", is(10)))
                .andExpect(jsonPath("$[0].action", is("UPDATE_CONFIG")))
                .andExpect(jsonPath("$[0].userId", is(2)))
                .andExpect(jsonPath("$[0].userLogin", is("soigneur_ara")))
                .andExpect(jsonPath("$[1].logId", is(11)))
                .andExpect(jsonPath("$[1].userId").value(nullValue()))
                .andExpect(jsonPath("$[1].userLogin").value(nullValue()));
    }

    @Test
    @DisplayName("GET /audit-logs?userId=2 as ROLE_ADMIN should filter logs by target user")
    void getAuditLogs_AsAdminWithUserIdFilter_ShouldReturnFilteredLogs() throws Exception {
        when(auditService.getAuditLogs(2)).thenReturn(List.of(userLog));

        mockMvc.perform(get("/audit-logs")
                        .param("userId", "2")
                        .requestAttr("userId", 1)
                        .requestAttr("role", UserService.ROLE_ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].userId", is(2)));
    }

    @Test
    @DisplayName("GET /audit-logs as ROLE_SOIGNEUR should return 403 Forbidden")
    void getAuditLogs_AsCaretaker_ShouldReturn403Forbidden() throws Exception {
        mockMvc.perform(get("/audit-logs")
                        .requestAttr("userId", 2)
                        .requestAttr("role", UserService.ROLE_SOIGNEUR))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));

        verify(auditService, never()).getAuditLogs(any());
    }

    @Test
    @DisplayName("GET /audit-logs as ROLE_CHERCHEUR should return 403 Forbidden")
    void getAuditLogs_AsResearcher_ShouldReturn403Forbidden() throws Exception {
        mockMvc.perform(get("/audit-logs")
                        .requestAttr("userId", 3)
                        .requestAttr("role", UserService.ROLE_CHERCHEUR))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));

        verify(auditService, never()).getAuditLogs(any());
    }

    @Test
    @DisplayName("GET /audit-logs without authentication should return 401 Unauthorized")
    void getAuditLogs_WhenUnauthenticated_ShouldReturn401Unauthorized() throws Exception {
        mockMvc.perform(get("/audit-logs"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));
    }
}