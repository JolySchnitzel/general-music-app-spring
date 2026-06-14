package lv.rgsl.generalmusicapp.service;

import lv.rgsl.generalmusicapp.dto.AddTrackToPlaylistDto;
import lv.rgsl.generalmusicapp.dto.PlaylistFormDto;
import lv.rgsl.generalmusicapp.model.AppUser;
import lv.rgsl.generalmusicapp.model.Playlist;
import lv.rgsl.generalmusicapp.model.PlaylistTrack;
import lv.rgsl.generalmusicapp.model.Track;
import lv.rgsl.generalmusicapp.repository.PlaylistRepository;
import lv.rgsl.generalmusicapp.repository.PlaylistTrackRepository;
import lv.rgsl.generalmusicapp.repository.TrackRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class PlaylistService {
    private final PlaylistRepository playlistRepository;
    private final TrackRepository trackRepository;
    private final PlaylistTrackRepository playlistTrackRepository;
    private final AuditLogService auditLogService;
    private final FileStorageService fileStorageService;
    private final Messages messages;

    public PlaylistService(PlaylistRepository playlistRepository,
                           TrackRepository trackRepository,
                           PlaylistTrackRepository playlistTrackRepository,
                           AuditLogService auditLogService,
                           FileStorageService fileStorageService,
                           Messages messages) {
        this.playlistRepository = playlistRepository;
        this.trackRepository = trackRepository;
        this.playlistTrackRepository = playlistTrackRepository;
        this.auditLogService = auditLogService;
        this.fileStorageService = fileStorageService;
        this.messages = messages;
    }

    public List<Playlist> findActivePlaylists(AppUser owner) {
        return playlistRepository.findByOwnerAndDeletedAtIsNullOrderByCreatedAtDesc(owner);
    }

    public Playlist findOwnedActivePlaylist(Long id, AppUser owner) {
        return playlistRepository.findByIdAndOwnerAndDeletedAtIsNull(id, owner)
                .orElseThrow(() -> new IllegalArgumentException(messages.get("error.playlist.notFound")));
    }

    @Transactional
    public Playlist createPlaylist(AppUser owner, PlaylistFormDto dto, MultipartFile coverImage) throws IOException {
        Playlist playlist = new Playlist();
        playlist.setName(dto.getName());
        playlist.setDescription(dto.getDescription());
        playlist.setOwner(owner);

        if (coverImage != null && !coverImage.isEmpty()) {
            playlist.setCoverImagePath(fileStorageService.storePlaylistCover(coverImage));
        }

        Playlist saved = playlistRepository.save(playlist);
        auditLogService.log(owner, "PLAYLIST_CREATED", "Created playlist: " + saved.getName());
        return saved;
    }

    @Transactional
    public void updatePlaylist(Long id,
                               AppUser owner,
                               PlaylistFormDto dto,
                               MultipartFile coverImage,
                               boolean removeCover) throws IOException {
        Playlist playlist = findOwnedActivePlaylist(id, owner);
        playlist.setName(dto.getName());
        playlist.setDescription(dto.getDescription());
        playlist.setUpdatedAt(LocalDateTime.now());

        if (removeCover && playlist.getCoverImagePath() != null) {
            fileStorageService.deleteIfExists(playlist.getCoverImagePath());
            playlist.setCoverImagePath(null);
        }

        if (coverImage != null && !coverImage.isEmpty()) {
            String oldCover = playlist.getCoverImagePath();
            String newCover = fileStorageService.storePlaylistCover(coverImage);
            playlist.setCoverImagePath(newCover);
            fileStorageService.deleteIfExists(oldCover);
        }

        playlistRepository.save(playlist);
        auditLogService.log(owner, "PLAYLIST_UPDATED", "Updated playlist: " + playlist.getName());
    }

    @Transactional
    public void softDeletePlaylist(Long id, AppUser owner) {
        Playlist playlist = findOwnedActivePlaylist(id, owner);
        playlist.setDeletedAt(LocalDateTime.now());
        playlistRepository.save(playlist);
        auditLogService.log(owner, "PLAYLIST_SOFT_DELETED", "Soft-deleted playlist: " + playlist.getName());
    }

    @Transactional
    public PlaylistTrack addTrackToPlaylist(AppUser owner, AddTrackToPlaylistDto dto) {
        Playlist playlist = findOwnedActivePlaylist(dto.getPlaylistId(), owner);
        var sourcePlatform = dto.getSourcePlatform();
        String externalId = trimToLength(dto.getExternalTrackId(), 160);

        Track track = trackRepository.findBySourcePlatformAndExternalTrackId(sourcePlatform, externalId)
                .orElseGet(() -> {
                    Track newTrack = new Track();
                    newTrack.setTitle(trimToLength(dto.getTitle(), 220));
                    newTrack.setArtist(trimToLength(dto.getArtist(), 220));
                    newTrack.setSourcePlatform(sourcePlatform);
                    newTrack.setExternalTrackId(externalId);
                    newTrack.setExternalUrl(buildExternalUrl(sourcePlatform, externalId));
                    newTrack.setAlbumImageUrl(safeImageUrl(dto.getAlbumImageUrl()));
                    return trackRepository.save(newTrack);
                });

        if (playlistTrackRepository.existsByPlaylistAndTrack(playlist, track)) {
            throw new IllegalArgumentException(messages.get("error.track.duplicate"));
        }

        PlaylistTrack playlistTrack = new PlaylistTrack();
        playlistTrack.setPlaylist(playlist);
        playlistTrack.setTrack(track);
        playlistTrack.setPosition(playlist.getPlaylistTracks().size() + 1);
        PlaylistTrack saved = playlistTrackRepository.save(playlistTrack);
        auditLogService.log(owner, "TRACK_ADDED", "Added track " + track.getTitle() + " to playlist " + playlist.getName());
        return saved;
    }

    @Transactional
    public void removeTrackFromPlaylist(AppUser owner, Long playlistId, Long playlistTrackId) {
        Playlist playlist = findOwnedActivePlaylist(playlistId, owner);
        PlaylistTrack playlistTrack = playlistTrackRepository.findByIdAndPlaylist(playlistTrackId, playlist)
                .orElseThrow(() -> new IllegalArgumentException(messages.get("error.track.notFound")));
        String trackTitle = playlistTrack.getTrack().getTitle();
        playlistTrackRepository.delete(playlistTrack);
        auditLogService.log(owner, "TRACK_REMOVED", "Removed track " + trackTitle + " from playlist " + playlist.getName());
    }

    private String buildExternalUrl(lv.rgsl.generalmusicapp.model.SourcePlatform sourcePlatform, String externalId) {
        return switch (sourcePlatform) {
            case SPOTIFY -> "https://open.spotify.com/track/" + externalId;
            case YOUTUBE -> "https://www.youtube.com/watch?v=" + externalId;
        };
    }

    private String safeImageUrl(String imageUrl) {
        String value = trimToLength(imageUrl, 1000);
        if (value.isBlank()) {
            return "/images/album-placeholder.svg";
        }
        String lower = value.toLowerCase();
        if (lower.startsWith("https://") || lower.startsWith("http://") || lower.startsWith("/images/")) {
            return value;
        }
        return "/images/album-placeholder.svg";
    }

    private String trimToLength(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }

    public List<Playlist> findDeletedPlaylists() {
        return playlistRepository.findByDeletedAtIsNotNullOrderByDeletedAtDesc();
    }

    @Transactional
    public void restorePlaylist(Long id, AppUser admin) {
        Playlist playlist = playlistRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException(messages.get("error.playlist.notFoundSimple")));
        playlist.setDeletedAt(null);
        playlistRepository.save(playlist);
        auditLogService.log(admin, "PLAYLIST_RESTORED", "Restored playlist: " + playlist.getName());
    }
}
