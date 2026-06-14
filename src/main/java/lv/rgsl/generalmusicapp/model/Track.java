package lv.rgsl.generalmusicapp.model;

import jakarta.persistence.*;

@Entity
@Table(
        name = "tracks",
        uniqueConstraints = @UniqueConstraint(columnNames = {"source_platform", "external_track_id"})
)
public class Track {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 220)
    private String title;

    @Column(nullable = false, length = 220)
    private String artist;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_platform", nullable = false, length = 40)
    private SourcePlatform sourcePlatform;

    @Column(name = "external_track_id", nullable = false, length = 160)
    private String externalTrackId;

    @Column(length = 1000)
    private String externalUrl;

    @Column(length = 1000)
    private String albumImageUrl;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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
