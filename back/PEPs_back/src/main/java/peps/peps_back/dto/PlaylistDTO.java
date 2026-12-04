package peps.peps_back.dto;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import peps.peps_back.domain.Playlist;
import peps.peps_back.domain.PlaylistSound;

/**
 * Data Transfer Object representing an audio {@link Playlist} and its
 * ordered track list.
 *
 * @author Franco Valdebenito
 * @version 1.0
 */
public class PlaylistDTO {

    private Integer playlistId;
    private String name;
    private String playbackMode;
    private List<PlaylistSoundDTO> sounds;

    public PlaylistDTO() {
    }

    /**
     * Full constructor for explicit DTO instantiation.
     *
     * @param playlistId   unique playlist identifier
     * @param name         playlist name
     * @param playbackMode playback strategy ({@code SEQUENTIAL}, {@code RANDOM})
     * @param sounds       ordered list of tracks in the playlist
     */
    public PlaylistDTO(
            Integer playlistId,
            String name,
            String playbackMode,
            List<PlaylistSoundDTO> sounds) {
        this.playlistId = playlistId;
        this.name = name;
        this.playbackMode = playbackMode;
        this.sounds = sounds;
    }

    /**
     * Maps a {@link Playlist} entity without loading track entries.
     *
     * @param playlist domain entity
     * @return mapped DTO with an empty track list
     */
    public static PlaylistDTO fromEntity(Playlist playlist) {
        return fromEntity(playlist, Collections.emptyList());
    }

    /**
     * Maps a {@link Playlist} entity along with its ordered {@link PlaylistSound} entries.
     *
     * @param playlist domain entity
     * @param entries  ordered playlist track entries
     * @return mapped DTO, or {@code null} if playlist is {@code null}
     */
    public static PlaylistDTO fromEntity(Playlist playlist, List<PlaylistSound> entries) {
        if (playlist == null) {
            return null;
        }
        List<PlaylistSoundDTO> trackDtos = (entries == null)
                ? Collections.emptyList()
                : entries.stream()
                .map(PlaylistSoundDTO::fromEntity)
                .collect(Collectors.toList());

        return new PlaylistDTO(
                playlist.getPlaylistId(),
                playlist.getName(),
                playlist.getPlaybackMode(),
                trackDtos
        );
    }

    public Integer getPlaylistId() {
        return playlistId;
    }

    public void setPlaylistId(Integer playlistId) {
        this.playlistId = playlistId;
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

    public List<PlaylistSoundDTO> getSounds() {
        return sounds;
    }

    public void setSounds(List<PlaylistSoundDTO> sounds) {
        this.sounds = sounds;
    }
}