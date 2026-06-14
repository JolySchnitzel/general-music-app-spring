package lv.rgsl.generalmusicapp.repository;

import lv.rgsl.generalmusicapp.model.SourcePlatform;
import lv.rgsl.generalmusicapp.model.Track;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface TrackRepository extends JpaRepository<Track, Long> {
    Optional<Track> findBySourcePlatformAndExternalTrackId(SourcePlatform sourcePlatform, String externalTrackId);
}
