package peps.peps_back.controllers;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import peps.peps_back.domain.Sound;
import peps.peps_back.services.AudioJobPublisher;
import peps.peps_back.services.SoundService;

import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Unit tests for {@link RedisAudioController}.
 *
 * @author Franco Valdebenito
 * @version 1.0
 */
@ExtendWith(MockitoExtension.class)
class RedisAudioControllerTest {

    @Mock
    private AudioJobPublisher audioJobPublisher;

    @Mock
    private SoundService soundService;

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private ValueOperations<String, Object> valueOperations;

    @InjectMocks
    private RedisAudioController redisAudioController;

    private MockMvc mockMvc;
    private Sound sampleSound;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(redisAudioController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        sampleSound = new Sound();
        sampleSound.setSoundId(10);
        sampleSound.setName("Macaw Greeting");
    }

    @Test
    @DisplayName("POST /audio/upload should encode audio and publish upload job to Redis")
    void triggerUploadJob_WhenValid_ShouldPublishAndReturn202() throws Exception {
        byte[] rawBytes = "RIFF-WAV".getBytes(StandardCharsets.UTF_8);
        String expectedBase64 = Base64.getEncoder().encodeToString(rawBytes);
        MockMultipartFile file = new MockMultipartFile(
                "file", "greeting.wav", "audio/wav", rawBytes);

        when(soundService.getSoundById(10)).thenReturn(sampleSound);

        mockMvc.perform(multipart("/audio/upload")
                        .file(file)
                        .param("soundId", "10"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.jobId", is(notNullValue())))
                .andExpect(jsonPath("$.soundId", is("10")));

        verify(audioJobPublisher).publishUploadJob(
                anyString(),
                eq(10),
                eq("Macaw Greeting"),
                eq(expectedBase64),
                eq("audio/wav")
        );
    }

    @Test
    @DisplayName("POST /audio/download/{soundId} should queue retrieval job and return 202")
    void triggerDownloadJob_WhenSoundExists_ShouldPublishAndReturn202() throws Exception {
        when(soundService.getSoundById(10)).thenReturn(sampleSound);

        mockMvc.perform(post("/audio/download/10"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.jobId", is(notNullValue())));

        verify(audioJobPublisher).publishRetrievalJob(anyString(), eq(10));
    }

    @Test
    @DisplayName("POST /audio/download/{soundId} when sound is missing should return 404")
    void triggerDownloadJob_WhenSoundMissing_ShouldReturn404() throws Exception {
        when(soundService.getSoundById(999)).thenThrow(new NoSuchElementException("Sound not found"));

        mockMvc.perform(post("/audio/download/999"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /audio/download/status/{jobId} should return PROCESSING, READY, and ERROR states")
    void getDownloadStatus_ShouldReflectRedisState() throws Exception {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("ready-audio:job-1")).thenReturn(null);
        when(valueOperations.get("ready-audio:job-2")).thenReturn("UklGRg==");
        when(valueOperations.get("ready-audio:job-3")).thenReturn("ERROR:MinIO timeout");

        mockMvc.perform(get("/audio/download/status/job-1"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status", is("PROCESSING")));

        mockMvc.perform(get("/audio/download/status/job-2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("READY")))
                .andExpect(jsonPath("$.audioBase64", is("UklGRg==")));

        mockMvc.perform(get("/audio/download/status/job-3"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status", is("ERROR")))
                .andExpect(jsonPath("$.detail", is("MinIO timeout")));
    }
}