package peps.peps_back.dto;

import java.time.LocalDateTime;
import peps.peps_back.domain.Interaction;
import peps.peps_back.domain.IoTModule;
import peps.peps_back.domain.Sound;
import peps.peps_back.domain.Species;

/**
 * Data Transfer Object representing an animal-device {@link Interaction}
 * with flattened module, species, and sound metadata.
 *
 * @author Franco Valdebenito
 * @version 2.0
 */
public class InteractionDTO {

    private Integer interactionId;
    private String interactionType;
    private LocalDateTime triggeredAt;
    private Integer moduleId;
    private String moduleName;
    private Integer speciesId;
    private String speciesName;
    private Integer soundId;
    private String soundName;

    public InteractionDTO() {
    }

    /**
     * Full constructor for explicit DTO instantiation.
     *
     * @param interactionId   unique interaction identifier
     * @param interactionType type of physical or sensor interaction
     * @param triggeredAt     timestamp when the interaction occurred
     * @param moduleId        identifier of the recording IoT module
     * @param moduleName      name of the recording IoT module
     * @param speciesId       identifier of the enclosure's species
     * @param speciesName     name of the enclosure's species
     * @param soundId         optional identifier of the triggered sound
     * @param soundName       optional name of the triggered sound
     */
    public InteractionDTO(
            Integer interactionId,
            String interactionType,
            LocalDateTime triggeredAt,
            Integer moduleId,
            String moduleName,
            Integer speciesId,
            String speciesName,
            Integer soundId,
            String soundName) {
        this.interactionId = interactionId;
        this.interactionType = interactionType;
        this.triggeredAt = triggeredAt;
        this.moduleId = moduleId;
        this.moduleName = moduleName;
        this.speciesId = speciesId;
        this.speciesName = speciesName;
        this.soundId = soundId;
        this.soundName = soundName;
    }

    /**
     * Maps an {@link Interaction} domain entity into a flat {@link InteractionDTO}.
     *
     * @param interaction domain entity to project
     * @return mapped DTO, or {@code null} if input is {@code null}
     */
    public static InteractionDTO fromEntity(Interaction interaction) {
        if (interaction == null) {
            return null;
        }
        IoTModule module = interaction.getModule();
        Species species = (module != null) ? module.getSpecies() : null;
        Sound sound = interaction.getSound();

        return new InteractionDTO(
                interaction.getInteractionId(),
                interaction.getInteractionType(),
                interaction.getTriggeredAt(),
                module != null ? module.getModuleId() : null,
                module != null ? module.getName() : null,
                species != null ? species.getSpeciesId() : null,
                species != null ? species.getName() : null,
                sound != null ? sound.getSoundId() : null,
                sound != null ? sound.getName() : null
        );
    }

    public Integer getInteractionId() {
        return interactionId;
    }

    public void setInteractionId(Integer interactionId) {
        this.interactionId = interactionId;
    }

    public String getInteractionType() {
        return interactionType;
    }

    public void setInteractionType(String interactionType) {
        this.interactionType = interactionType;
    }

    public LocalDateTime getTriggeredAt() {
        return triggeredAt;
    }

    public void setTriggeredAt(LocalDateTime triggeredAt) {
        this.triggeredAt = triggeredAt;
    }

    public Integer getModuleId() {
        return moduleId;
    }

    public void setModuleId(Integer moduleId) {
        this.moduleId = moduleId;
    }

    public String getModuleName() {
        return moduleName;
    }

    public void setModuleName(String moduleName) {
        this.moduleName = moduleName;
    }

    public Integer getSpeciesId() {
        return speciesId;
    }

    public void setSpeciesId(Integer speciesId) {
        this.speciesId = speciesId;
    }

    public String getSpeciesName() {
        return speciesName;
    }

    public void setSpeciesName(String speciesName) {
        this.speciesName = speciesName;
    }

    public Integer getSoundId() {
        return soundId;
    }

    public void setSoundId(Integer soundId) {
        this.soundId = soundId;
    }

    public String getSoundName() {
        return soundName;
    }

    public void setSoundName(String soundName) {
        this.soundName = soundName;
    }
}