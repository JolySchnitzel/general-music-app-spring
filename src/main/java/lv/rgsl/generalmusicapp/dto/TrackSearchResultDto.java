package lv.rgsl.generalmusicapp.dto;

import lv.rgsl.generalmusicapp.model.SourcePlatform;

public class TrackSearchResultDto {
    private String title;
    private String artist;
    private SourcePlatform sourcePlatform;
    private String externalTrackId;
    private String externalUrl;
    private String albumImageUrl;

    public TrackSearchResultDto() {
    }

    public TrackSearchResultDto(String title, String artist, SourcePlatform sourcePlatform, String externalTrackId, String externalUrl, String albumImageUrl) {
        this.title = title;
        this.artist = artist;
        this.sourcePlatform = sourcePlatform;
        this.externalTrackId = externalTrackId;
        this.externalUrl = externalUrl;
        this.albumImageUrl = albumImageUrl;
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

    public String getExternalUrl() {
        return externalUrl;
    }

    public void setExternalUrl(String externalUrl) {
        this.externalUrl = externalUrl;
    }

    public String getAlbumImageUrl() {
        return albumImageUrl;
    }

    public void setAlbumImageUrl(String albumImageUrl) {
        this.albumImageUrl = albumImageUrl;
    }
}
