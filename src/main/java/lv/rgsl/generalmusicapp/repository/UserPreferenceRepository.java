package lv.rgsl.generalmusicapp.repository;

import lv.rgsl.generalmusicapp.model.AppUser;
import lv.rgsl.generalmusicapp.model.UserPreference;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface UserPreferenceRepository extends JpaRepository<UserPreference, Long> {
    Optional<UserPreference> findByUser(AppUser user);
}
