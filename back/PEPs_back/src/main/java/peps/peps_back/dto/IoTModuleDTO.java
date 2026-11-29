package peps.peps_back.dto;

import java.time.LocalDateTime;
import peps.peps_back.domain.IoTModule;
import peps.peps_back.domain.Playlist;
import peps.peps_back.domain.Species;

/**
 * Data Transfer Object representing an {@link IoTModule} with flattened
 * species and playlist metadata, preventing lazy JPA proxy serialization issues.
 *
 * @author Franco Valdebenito
 * @version 1.0
 */
public class IoTModuleDTO {

    private Integer moduleId;
    private String name;
    private String ipAddress;
    private String status;
    private Integer batteryLevel;
    private Integer volume;
    private String currentMode;
    private Boolean isActive;
    private LocalDateTime lastSeenAt;
    private Integer speciesId;
    private String speciesName;
    private Integer playlistId;
    private String playlistName;


    public IoTModuleDTO() {
    }

    /**
     * Full constructor for explicit DTO instantiation.
     *
     * @param moduleId     unique module identifier
     * @param name         human-readable module name
     * @param ipAddress    network IP address of the ESP32 module
     * @param status       connectivity status ({@code ONLINE}, {@code OFFLINE}, {@code ERROR})
     * @param batteryLevel optional battery percentage (0-100)
     * @param volume       configured speaker volume (0-100)
     * @param currentMode  configured operation mode
     * @param isActive     whether the module is enabled in the system
     * @param lastSeenAt   timestamp of the latest heartbeat or communication
     * @param speciesId    identifier of the enclosure's species
     * @param speciesName  name of the enclosure's species
     * @param playlistId   optional identifier of the currently assigned playlist
     * @param playlistName optional name of the currently assigned playlist
     */
    public IoTModuleDTO(
            Integer moduleId,
            String name,
            String ipAddress,
            String status,
            Integer batteryLevel,
            Integer volume,
            String currentMode,
            Boolean isActive,
            LocalDateTime lastSeenAt,
            Integer speciesId,
            String speciesName,
            Integer playlistId,
            String playlistName) {
        this.moduleId = moduleId;
        this.name = name;
        this.ipAddress = ipAddress;
        this.status = status;
        this.batteryLevel = batteryLevel;
        this.volume = volume;
        this.currentMode = currentMode;
        this.isActive = isActive;
        this.lastSeenAt = lastSeenAt;
        this.speciesId = speciesId;
        this.speciesName = speciesName;
        this.playlistId = playlistId;
        this.playlistName = playlistName;
    }

    /**
     * Maps an {@link IoTModule} domain entity into a flat {@link IoTModuleDTO}.
     *
     * @param module domain entity to project
     * @return mapped DTO, or {@code null} if the input entity is {@code null}
     */
    public static IoTModuleDTO fromEntity(IoTModule module) {
        if (module == null) {
            return null;
        }
        Species species = module.getSpecies();
        Playlist playlist = module.getPlaylist();

        return new IoTModuleDTO(
                module.getModuleId(),
                module.getName(),
                module.getIpAddress(),
                module.getStatus(),
                module.getBatteryLevel(),
                module.getVolume(),
                module.getCurrentMode(),
                module.getIsActive(),
                module.getLastSeenAt(),
                species != null ? species.getSpeciesId() : null,
                species != null ? species.getName() : null,
                playlist != null ? playlist.getPlaylistId() : null,
                playlist != null ? playlist.getName() : null
        );
    }

    public Integer getModuleId() {
        return moduleId;
    }

    public void setModuleId(Integer moduleId) {
        this.moduleId = moduleId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public void setIpAddress(String ipAddress) {
        this.ipAddress = ipAddress;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getBatteryLevel() {
        return batteryLevel;
    }

    public void setBatteryLevel(Integer batteryLevel) {
        this.batteryLevel = batteryLevel;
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

    public Boolean getIsActive() {
        return isActive;
    }

    public void setIsActive(Boolean isActive) {
        this.isActive = isActive;
    }

    public LocalDateTime getLastSeenAt() {
        return lastSeenAt;
    }

    public void setLastSeenAt(LocalDateTime lastSeenAt) {
        this.lastSeenAt = lastSeenAt;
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

    public Integer getPlaylistId() {
        return playlistId;
    }

    public void setPlaylistId(Integer playlistId) {
        this.playlistId = playlistId;
    }

    public String getPlaylistName() {
        return playlistName;
    }

    public void setPlaylistName(String playlistName) {
        this.playlistName = playlistName;
    }
}