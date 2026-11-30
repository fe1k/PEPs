package peps.peps_back.dto;

/**
 * Request payload for recording an enclosure interaction event
 * triggered by an IoT module (and optionally linked to a played sound).
 *
 * @author Franco Valdebenito
 * @version 2.0
 */
public class RecordInteractionRequest {

    private Integer moduleId;
    private Integer soundId;
    private String interactionType;

    public RecordInteractionRequest() {
    }

    /**
     * Parameterized constructor for interaction telemetry payloads.
     *
     * @param moduleId        identifier of the IoT module recording the event
     * @param soundId         optional identifier of the sound triggered during the interaction
     * @param interactionType interaction category (e.g., {@code BEAK_PULL}, {@code PROXIMITY_SENSOR})
     */
    public RecordInteractionRequest(Integer moduleId, Integer soundId, String interactionType) {
        this.moduleId = moduleId;
        this.soundId = soundId;
        this.interactionType = interactionType;
    }

    public Integer getModuleId() {
        return moduleId;
    }

    public void setModuleId(Integer moduleId) {
        this.moduleId = moduleId;
    }

    public Integer getSoundId() {
        return soundId;
    }

    public void setSoundId(Integer soundId) {
        this.soundId = soundId;
    }

    public String getInteractionType() {
        return interactionType;
    }

    public void setInteractionType(String interactionType) {
        this.interactionType = interactionType;
    }
}