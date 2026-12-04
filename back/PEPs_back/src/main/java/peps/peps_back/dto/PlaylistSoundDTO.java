package peps.peps_back.dto;

import peps.peps_back.domain.PlaylistSound;

/**
 * Data Transfer Object representing an ordered track entry within a playlist.
 *
 * @author Franco Valdebenito
 * @version 1.0
 */
public class PlaylistSoundDTO {

    private Integer playlistSoundId;
    private Integer playOrder;
    private SoundDTO sound;

    public PlaylistSoundDTO() {
    }

    /**
     * Full constructor for explicit DTO instantiation.
     *
     * @param playlistSoundId associative row primary key
     * @param playOrder       1-based playback order position
     * @param sound           embedded sound metadata projection
     */
    public PlaylistSoundDTO(Integer playlistSoundId, Integer playOrder, SoundDTO sound) {
        this.playlistSoundId = playlistSoundId;
        this.playOrder = playOrder;
        this.sound = sound;
    }

    /**
     * Maps a {@link PlaylistSound} entity into a {@link PlaylistSoundDTO}.
     *
     * @param entry associative domain entity
     * @return mapped DTO, or {@code null} if input is {@code null}
     */
    public static PlaylistSoundDTO fromEntity(PlaylistSound entry) {
        if (entry == null) {
            return null;
        }
        return new PlaylistSoundDTO(
                entry.getPlaylistSoundId(),
                entry.getPlayOrder(),
                SoundDTO.fromEntity(entry.getSound())
        );
    }

    public Integer getPlaylistSoundId() {
        return playlistSoundId;
    }

    public void setPlaylistSoundId(Integer playlistSoundId) {
        this.playlistSoundId = playlistSoundId;
    }

    public Integer getPlayOrder() {
        return playOrder;
    }

    public void setPlayOrder(Integer playOrder) {
        this.playOrder = playOrder;
    }

    public SoundDTO getSound() {
        return sound;
    }

    public void setSound(SoundDTO sound) {
        this.sound = sound;
    }
}