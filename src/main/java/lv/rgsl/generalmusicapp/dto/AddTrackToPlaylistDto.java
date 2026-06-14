package lv.rgsl.generalmusicapp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lv.rgsl.generalmusicapp.model.SourcePlatform;

public class AddTrackToPlaylistDto {
    @NotNull
    @Positive
    private Long playlistId;

    @NotBlank
    @Size(max = 220)
    private String title;

    @NotBlank
    @Size(max = 220)
    private String artist;

    @NotNull
    private SourcePlatform sourcePlatform;

    @NotBlank
    @Size(max = 160)
    private String externalTrackId;

    @Size(max = 1000)
    private String albumImageUrl;

    public Long getPlaylistId() {
        return playlistId;
    }

    public void setPlaylistId(Long playlistId) {
        this.playlistId = playlistId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getArtist() {
        return artist;
    }

    public void setArtist(String artist) {
        this.artist = artist;
    }

    public SourcePlatform getSourcePlatform() {
        return sourcePlatform;
    }

    public void setSourcePlatform(SourcePlatform sourcePlatform) {
        this.sourcePlatform = sourcePlatform;
    }

    public String getExternalTrackId() {
        return externalTrackId;
    }

    public void setExternalTrackId(String externalTrackId) {
        this.externalTrackId = externalTrackId;
    }

    public String getAlbumImageUrl() {
        return albumImageUrl;
    }

    public void setAlbumImageUrl(String albumImageUrl) {
        this.albumImageUrl = albumImageUrl;
    }
}
