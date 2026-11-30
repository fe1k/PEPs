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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import peps.peps_back.domain.Sound;
import peps.peps_back.services.AuditService;
import peps.peps_back.services.SoundService;
import peps.peps_back.services.UserService;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Unit tests for {@link SoundController}.
 *
 * @author Franco Valdebenito
 * @version 2.0
 */
@ExtendWith(MockitoExtension.class)
class SoundControllerTest {

    @Mock
    private SoundService soundService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private SoundController soundController;

    private MockMvc mockMvc;
    private Sound readySound;
    private Sound pendingSound;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        mockMvc = MockMvcBuilders.standaloneSetup(soundController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(
                        new ByteArrayHttpMessageConverter(),
                        new MappingJackson2HttpMessageConverter(objectMapper))
                .build();

        readySound = new Sound();
        readySound.setSoundId(10);
        readySound.setName("Rainforest Dawn");
        readySound.setSoundType("AMBIENT");
        readySound.setExtension("wav");
        readySound.setMinioKey("ambient/2026/rainforest_dawn.wav");
        readySound.setDurationSeconds(45);
        readySound.setCreatedAt(LocalDateTime.of(2026, 11, 29, 10, 0));

        pendingSound = new Sound();
        pendingSound.setSoundId(11);
        pendingSound.setName("Macaw Call");
        pendingSound.setSoundType("EFFECT");
        pendingSound.setExtension("mp3");
        pendingSound.setMinioKey("PENDING:job-uuid-123");
        pendingSound.setDurationSeconds(8);
        pendingSound.setCreatedAt(LocalDateTime.of(2026, 11, 29, 10, 5));
    }

    @Test
    @DisplayName("GET /sounds as authenticated user should return 200 OK with ready status flags")
    void listSounds_WhenAuthenticated_ShouldReturnSoundDtoList() throws Exception {
        when(soundService.getAllSounds()).thenReturn(List.of(readySound, pendingSound));

        mockMvc.perform(get("/sounds")
                        .requestAttr("userId", 3)
                        .requestAttr("role", UserService.ROLE_CHERCHEUR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].soundId", is(10)))
                .andExpect(jsonPath("$[0].ready", is(true)))
                .andExpect(jsonPath("$[0].minioKey").doesNotExist())
                .andExpect(jsonPath("$[1].soundId", is(11)))
                .andExpect(jsonPath("$[1].ready", is(false)));
    }

    @Test
    @DisplayName("GET /sounds?type=EFFECT should filter by soundType")
    void listSounds_WithTypeFilter_ShouldDelegateToGetSoundsByType() throws Exception {
        when(soundService.getSoundsByType("EFFECT")).thenReturn(List.of(pendingSound));

        mockMvc.perform(get("/sounds")
                        .param("type", "EFFECT")
                        .requestAttr("userId", 2)
                        .requestAttr("role", UserService.ROLE_SOIGNEUR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name", is("Macaw Call")));
    }

    @Test
    @DisplayName("GET /sounds/{id}/file should stream audio bytes with proper MIME Content-Type")
    void downloadSoundFile_WhenReady_ShouldReturnAudioBytes() throws Exception {
        byte[] dummyWav = "RIFF-WAVE-DATA".getBytes(StandardCharsets.UTF_8);
        when(soundService.getSoundById(10)).thenReturn(readySound);
        when(soundService.downloadSoundFile(10)).thenReturn(dummyWav);

        mockMvc.perform(get("/sounds/10/file")
                        .requestAttr("userId", 3)
                        .requestAttr("role", UserService.ROLE_CHERCHEUR))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "audio/wav"))
                .andExpect(content().bytes(dummyWav));
    }

    @Test
    @DisplayName("POST /sounds as ROLE_SOIGNEUR should queue upload and return 202 Accepted")
    void uploadSound_AsCaretaker_ShouldReturn202AcceptedAndAudit() throws Exception {
        byte[] audioContent = new byte[]{1, 2, 3, 4};
        MockMultipartFile multipartFile = new MockMultipartFile(
                "file", "macaw_call.mp3", "audio/mpeg", audioContent);

        when(soundService.registerNewSound(
                eq("Macaw Call"), eq("EFFECT"), eq("mp3"), eq(8), eq(audioContent)))
                .thenReturn(pendingSound);

        mockMvc.perform(multipart("/sounds")
                        .file(multipartFile)
                        .param("name", "Macaw Call")
                        .param("soundType", "EFFECT")
                        .param("durationSeconds", "8")
                        .requestAttr("userId", 2)
                        .requestAttr("role", UserService.ROLE_SOIGNEUR))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.soundId", is(11)))
                .andExpect(jsonPath("$.name", is("Macaw Call")))
                .andExpect(jsonPath("$.ready", is(false)));

        verify(auditService).logEntityAction(
                eq(2),
                eq("UPLOAD"),
                eq("Sound"),
                eq(11),
                any(String.class)
        );
    }

    @Test
    @DisplayName("POST /sounds as ROLE_CHERCHEUR should return 403 Forbidden")
    void uploadSound_AsResearcher_ShouldReturn403Forbidden() throws Exception {
        MockMultipartFile multipartFile = new MockMultipartFile(
                "file", "test.wav", "audio/wav", new byte[]{1, 2, 3});

        mockMvc.perform(multipart("/sounds")
                        .file(multipartFile)
                        .requestAttr("userId", 3)
                        .requestAttr("role", UserService.ROLE_CHERCHEUR))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));

        verify(soundService, never()).registerNewSound(any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("POST /sounds/{id}/prepare should trigger ESP32 transcoding and return 202 Accepted")
    void prepareAudioForDevice_AsAdmin_ShouldReturnJobId() throws Exception {
        when(soundService.requestDeviceAudioPreparation(10)).thenReturn("prep-job-99");

        mockMvc.perform(post("/sounds/10/prepare")
                        .requestAttr("userId", 1)
                        .requestAttr("role", UserService.ROLE_ADMIN))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.jobId", is("prep-job-99")))
                .andExpect(jsonPath("$.soundId", is(10)));
    }

    @Test
    @DisplayName("DELETE /sounds/{id} as ROLE_ADMIN should delete sound, audit, and return 204 No Content")
    void deleteSound_AsAdmin_ShouldReturn204NoContent() throws Exception {
        doNothing().when(soundService).deleteSound(10);

        mockMvc.perform(delete("/sounds/10")
                        .requestAttr("userId", 1)
                        .requestAttr("role", UserService.ROLE_ADMIN))
                .andExpect(status().isNoContent());

        verify(soundService).deleteSound(10);
        verify(auditService).logEntityAction(
                eq(1),
                eq("DELETE"),
                eq("Sound"),
                eq(10),
                any(String.class)
        );
    }
}