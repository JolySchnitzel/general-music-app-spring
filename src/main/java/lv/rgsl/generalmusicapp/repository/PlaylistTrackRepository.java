package lv.rgsl.generalmusicapp.repository;

import lv.rgsl.generalmusicapp.model.Playlist;
import lv.rgsl.generalmusicapp.model.PlaylistTrack;
import lv.rgsl.generalmusicapp.model.Track;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface PlaylistTrackRepository extends JpaRepository<PlaylistTrack, Long> {
    boolean existsByPlaylistAndTrack(Playlist playlist, Track track);
    Optional<PlaylistTrack> findByIdAndPlaylist(Long id, Playlist playlist);
}
