package peps.peps_back.dto;

/**
 * Request payload for creating a new audio playlist.
 *
 * @author Franco Valdebenito
 * @version 1.0
 */
public class CreatePlaylistRequest {

    private String name;
    private String playbackMode;

    public CreatePlaylistRequest() {
    }

    /**
     * Parameterized constructor for playlist creation requests.
     *
     * @param name         unique playlist name
     * @param playbackMode optional playback mode ({@code SEQUENTIAL} or {@code RANDOM})
     */
    public CreatePlaylistRequest(String name, String playbackMode) {
        this.name = name;
        this.playbackMode = playbackMode;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPlaybackMode() {
        return playbackMode;
    }

    public void setPlaybackMode(String playbackMode) {
        this.playbackMode = playbackMode;
    }
}