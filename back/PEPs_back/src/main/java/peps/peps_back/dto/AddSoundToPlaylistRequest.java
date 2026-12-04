package peps.peps_back.dto;

/**
 * Request payload for appending a sound to a playlist.
 *
 * @author Franco Valdebenito
 * @version 2.0
 */
public class AddSoundToPlaylistRequest {

    private Integer soundId;

    public AddSoundToPlaylistRequest() {
    }

    /**
     * Parameterized constructor for adding a sound to a playlist.
     *
     * @param soundId identifier of the sound to append
     */
    public AddSoundToPlaylistRequest(Integer soundId) {
        this.soundId = soundId;
    }

    public Integer getSoundId() {
        return soundId;
    }

    public void setSoundId(Integer soundId) {
        this.soundId = soundId;
    }
}