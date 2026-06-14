package lv.rgsl.generalmusicapp.repository;

import lv.rgsl.generalmusicapp.model.AppUser;
import lv.rgsl.generalmusicapp.model.Playlist;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface PlaylistRepository extends JpaRepository<Playlist, Long> {
    List<Playlist> findByOwnerAndDeletedAtIsNullOrderByCreatedAtDesc(AppUser owner);
    Optional<Playlist> findByIdAndOwnerAndDeletedAtIsNull(Long id, AppUser owner);
    List<Playlist> findByDeletedAtIsNotNullOrderByDeletedAtDesc();
}
