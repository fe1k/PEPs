package peps.peps_back.dto;

import java.time.LocalDateTime;
import peps.peps_back.domain.Sound;

/**
 * Data Transfer Object representing an audio catalog entry without
 * exposing internal MinIO object storage paths.
 *
 * @author Franco Valdebenito
 * @version 2.0
 */
public class SoundDTO {

    private Integer soundId;
    private String name;
    private String soundType;
    private String extension;
    private Integer durationSeconds;
    private Boolean ready;
    private LocalDateTime createdAt;

    public SoundDTO() {
    }

    /**
     * Full constructor for explicit DTO instantiation.
     *
     * @param soundId         unique sound identifier
     * @param name            human-readable sound label
     * @param soundType       semantic audio category (e.g., {@code AMBIENT}, {@code EFFECT})
     * @param extension       file extension without dot (e.g., {@code wav}, {@code mp3})
     * @param durationSeconds optional track duration in seconds
     * @param ready           {@code true} once asynchronous MinIO storage has completed
     * @param createdAt       creation timestamp
     */
    public SoundDTO(
            Integer soundId,
            String name,
            String soundType,
            String extension,
            Integer durationSeconds,
            Boolean ready,
            LocalDateTime createdAt) {
        this.soundId = soundId;
        this.name = name;
        this.soundType = soundType;
        this.extension = extension;
        this.durationSeconds = durationSeconds;
        this.ready = ready;
        this.createdAt = createdAt;
    }

    /**
     * Maps a {@link Sound} domain entity into a safe {@link SoundDTO}.
     *
     * @param sound domain entity to project
     * @return mapped DTO, or {@code null} if input is {@code null}
     */
    public static SoundDTO fromEntity(Sound sound) {
        if (sound == null) {
            return null;
        }
        String key = sound.getMinioKey();
        boolean isReady = key != null && !key.isBlank() && !key.startsWith("PENDING:");

        return new SoundDTO(
                sound.getSoundId(),
                sound.getName(),
                sound.getSoundType(),
                sound.getExtension(),
                sound.getDurationSeconds(),
                isReady,
                sound.getCreatedAt()
        );
    }

    public Integer getSoundId() {
        return soundId;
    }

    public void setSoundId(Integer soundId) {
        this.soundId = soundId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getSoundType() {
        return soundType;
    }

    public void setSoundType(String soundType) {
        this.soundType = soundType;
    }

    public String getExtension() {
        return extension;
    }

    public void setExtension(String extension) {
        this.extension = extension;
    }

    public Integer getDurationSeconds() {
        return durationSeconds;
    }

    public void setDurationSeconds(Integer durationSeconds) {
        this.durationSeconds = durationSeconds;
    }

    public Boolean getReady() {
        return ready;
    }

    public void setReady(Boolean ready) {
        this.ready = ready;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}