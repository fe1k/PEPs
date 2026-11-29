package peps.peps_back.controllers;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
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
import peps.peps_back.domain.Species;
import peps.peps_back.domain.User;
import peps.peps_back.dto.ChangePasswordRequest;
import peps.peps_back.dto.CreateUserRequest;
import peps.peps_back.dto.UpdateUserRequest;
import peps.peps_back.services.AuditService;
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
 * Unit tests for {@link UserController}.
 *
 * @author Franco Valdebenito
 * @version 1.0
 */
@ExtendWith(MockitoExtension.class)
class UserControllerTest {

    @Mock
    private UserService userService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private UserController userController;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    private Species macaws;
    private User adminUser;
    private User keeperUser;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        mockMvc = MockMvcBuilders.standaloneSetup(userController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .build();

        macaws = new Species("Macaws", "Interactive audio enrichment for macaws");
        macaws.setSpeciesId(1);

        adminUser = new User("franco.admin", "$2a$10$secretAdminHash", UserService.ROLE_ADMIN);
        adminUser.setUserId(1);
        adminUser.setIsActive(true);
        adminUser.setCreatedAt(LocalDateTime.of(2026, 11, 1, 9, 0));
        adminUser.setUpdatedAt(LocalDateTime.of(2026, 11, 1, 9, 0));

        keeperUser = new User("soigneur.ara", "$2a$10$secretKeeperHash", UserService.ROLE_SOIGNEUR);
        keeperUser.setUserId(2);
        keeperUser.setIsActive(true);
        keeperUser.setSupervisedSpecies(Set.of(macaws));
        keeperUser.setCreatedAt(LocalDateTime.of(2026, 11, 2, 10, 30));
        keeperUser.setUpdatedAt(LocalDateTime.of(2026, 11, 2, 10, 30));
    }

    @Test
    @DisplayName("GET /users as ROLE_ADMIN should return 200 OK with UserDTO list and no passwordHash")
    void getAllUsers_AsAdmin_ShouldReturnUserDtoList() throws Exception {
        when(userService.getAllUsers()).thenReturn(List.of(adminUser, keeperUser));

        mockMvc.perform(get("/users")
                        .requestAttr("role", UserService.ROLE_ADMIN)
                        .requestAttr("userId", 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].login", is("franco.admin")))
                .andExpect(jsonPath("$[0].role", is("ROLE_ADMIN")))
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist())
                .andExpect(jsonPath("$[1].login", is("soigneur.ara")))
                .andExpect(jsonPath("$[1].supervisedSpecies", hasSize(1)))
                .andExpect(jsonPath("$[1].supervisedSpecies[0].name", is("Macaws")))
                .andExpect(jsonPath("$[1].passwordHash").doesNotExist());
    }

    @Test
    @DisplayName("GET /users as ROLE_SOIGNEUR should return 403 Forbidden")
    void getAllUsers_AsNonAdmin_ShouldReturn403Forbidden() throws Exception {
        mockMvc.perform(get("/users")
                        .requestAttr("role", UserService.ROLE_SOIGNEUR)
                        .requestAttr("userId", 2))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));

        verify(userService, never()).getAllUsers();
    }

    @Test
    @DisplayName("GET /users without authentication should return 401 Unauthorized")
    void getAllUsers_WhenUnauthenticated_ShouldReturn401Unauthorized() throws Exception {
        mockMvc.perform(get("/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));

        verify(userService, never()).getAllUsers();
    }

    @Test
    @DisplayName("GET /users/{id} as ROLE_ADMIN should return 200 OK with target user")
    void getUserById_AsAdmin_ShouldReturnUserDto() throws Exception {
        when(userService.getUserById(2)).thenReturn(keeperUser);

        mockMvc.perform(get("/users/2")
                        .requestAttr("role", UserService.ROLE_ADMIN)
                        .requestAttr("userId", 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId", is(2)))
                .andExpect(jsonPath("$.login", is("soigneur.ara")))
                .andExpect(jsonPath("$.supervisedSpecies[0].speciesId", is(1)));
    }

    @Test
    @DisplayName("POST /users as ROLE_ADMIN should create user, log audit entry, and return 201 Created")
    void createUser_AsAdmin_ShouldCreateAndAudit() throws Exception {
        CreateUserRequest requestPayload = new CreateUserRequest(
                "chercheur.dauphin",
                "securePass123",
                UserService.ROLE_CHERCHEUR,
                true,
                List.of(1)
        );

        User savedUser = new User("chercheur.dauphin", "$2a$10$encoded", UserService.ROLE_CHERCHEUR);
        savedUser.setUserId(5);
        savedUser.setIsActive(true);
        savedUser.setSupervisedSpecies(Set.of(macaws));

        when(userService.createUser(any(User.class), eq(List.of(1)))).thenReturn(savedUser);

        mockMvc.perform(post("/users")
                        .requestAttr("role", UserService.ROLE_ADMIN)
                        .requestAttr("userId", 1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(requestPayload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId", is(5)))
                .andExpect(jsonPath("$.login", is("chercheur.dauphin")))
                .andExpect(jsonPath("$.role", is("ROLE_CHERCHEUR")))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        verify(auditService).logEntityAction(
                eq(1),
                eq("CREATE"),
                eq("User"),
                eq(5),
                any(String.class)
        );
    }

    @Test
    @DisplayName("POST /users with duplicate login should return 400 Bad Request")
    void createUser_WhenDuplicateLogin_ShouldReturn400BadRequest() throws Exception {
        CreateUserRequest duplicateRequest = new CreateUserRequest(
                "franco.admin", "pass123", UserService.ROLE_ADMIN, true, null
        );

        when(userService.createUser(any(User.class), eq(null)))
                .thenThrow(new IllegalArgumentException("Login 'franco.admin' is already in use."));

        mockMvc.perform(post("/users")
                        .requestAttr("role", UserService.ROLE_ADMIN)
                        .requestAttr("userId", 1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicateRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    @DisplayName("PUT /users/{id} as ROLE_ADMIN should update user and record audit log")
    void updateUser_AsAdmin_ShouldUpdateAndAudit() throws Exception {
        UpdateUserRequest updatePayload = new UpdateUserRequest(
                "soigneur.ara.lead", UserService.ROLE_SOIGNEUR, false, List.of(1)
        );

        User updatedUser = new User("soigneur.ara.lead", "$2a$10$secretKeeperHash", UserService.ROLE_SOIGNEUR);
        updatedUser.setUserId(2);
        updatedUser.setIsActive(false);
        updatedUser.setSupervisedSpecies(Set.of(macaws));

        when(userService.updateUser(2, "soigneur.ara.lead", UserService.ROLE_SOIGNEUR, false, List.of(1)))
                .thenReturn(updatedUser);

        mockMvc.perform(put("/users/2")
                        .requestAttr("role", UserService.ROLE_ADMIN)
                        .requestAttr("userId", 1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updatePayload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.login", is("soigneur.ara.lead")))
                .andExpect(jsonPath("$.isActive", is(false)));

        verify(auditService).logEntityAction(
                eq(1),
                eq("UPDATE"),
                eq("User"),
                eq(2),
                any(String.class)
        );
    }

    @Test
    @DisplayName("PUT /users/{id}/password as ROLE_ADMIN should update password and audit without leaking secret")
    void changePassword_AsAdmin_ShouldUpdatePasswordAndAudit() throws Exception {
        ChangePasswordRequest passwordPayload = new ChangePasswordRequest("newStrongPass99");
        doNothing().when(userService).changePassword(2, "newStrongPass99");

        mockMvc.perform(put("/users/2/password")
                        .requestAttr("role", UserService.ROLE_ADMIN)
                        .requestAttr("userId", 1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(passwordPayload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message", is("Password updated successfully.")));

        verify(userService).changePassword(2, "newStrongPass99");
        verify(auditService).logEntityAction(
                eq(1),
                eq("UPDATE_PASSWORD"),
                eq("User"),
                eq(2),
                eq("Updated password for user ID 2")
        );
    }

    @Test
    @DisplayName("PUT /users/{id}/species as ROLE_ADMIN should replace supervised species and audit")
    void updateUserSpecies_AsAdmin_ShouldUpdateSpeciesAndAudit() throws Exception {
        when(userService.updateUserSpecies(2, List.of(1))).thenReturn(keeperUser);

        mockMvc.perform(put("/users/2/species")
                        .requestAttr("role", UserService.ROLE_ADMIN)
                        .requestAttr("userId", 1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[1]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId", is(2)))
                .andExpect(jsonPath("$.supervisedSpecies", hasSize(1)))
                .andExpect(jsonPath("$.supervisedSpecies[0].name", is("Macaws")));

        verify(auditService).logEntityAction(
                eq(1),
                eq("UPDATE_SPECIES"),
                eq("User"),
                eq(2),
                any(String.class)
        );
    }
}