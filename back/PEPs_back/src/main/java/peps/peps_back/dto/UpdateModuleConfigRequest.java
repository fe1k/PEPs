package peps.peps_back.dto;

/**
 * Request payload for updating an IoT module's runtime configuration
 * (volume level and operating mode).
 *
 * @author Franco Valdebenito
 * @version 1   .0
 */
public class UpdateModuleConfigRequest {

    private Integer volume;
    private String currentMode;

    /**
     * Default constructor for Jackson deserialization.
     */
    public UpdateModuleConfigRequest() {
    }

    /**
     * Parameterized constructor for module configuration requests.
     *
     * @param volume      desired audio output volume (0 to 100)
     * @param currentMode desired module operation mode (e.g., {@code MANUAL}, {@code RANDOM}, {@code PROGRAMMED}, {@code SEQUENTIAL})
     */
    public UpdateModuleConfigRequest(Integer volume, String currentMode) {
        this.volume = volume;
        this.currentMode = currentMode;
    }

    public Integer getVolume() {
        return volume;
    }

    public void setVolume(Integer volume) {
        this.volume = volume;
    }

    public String getCurrentMode() {
        return currentMode;
    }

    public void setCurrentMode(String currentMode) {
        this.currentMode = currentMode;
    }
}