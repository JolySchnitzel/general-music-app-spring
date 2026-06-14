package lv.rgsl.generalmusicapp.repository;

import lv.rgsl.generalmusicapp.model.AppUser;
import lv.rgsl.generalmusicapp.model.LinkedAccount;
import lv.rgsl.generalmusicapp.model.SourcePlatform;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface LinkedAccountRepository extends JpaRepository<LinkedAccount, Long> {
    List<LinkedAccount> findByUserOrderByLinkedAtDesc(AppUser user);
    Optional<LinkedAccount> findByIdAndUser(Long id, AppUser user);
    Optional<LinkedAccount> findByUserAndService(AppUser user, SourcePlatform service);
}
