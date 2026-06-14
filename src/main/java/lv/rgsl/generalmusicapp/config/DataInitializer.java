package lv.rgsl.generalmusicapp.config;

import lv.rgsl.generalmusicapp.model.AppUser;
import lv.rgsl.generalmusicapp.model.Playlist;
import lv.rgsl.generalmusicapp.model.Role;
import lv.rgsl.generalmusicapp.model.UserPreference;
import lv.rgsl.generalmusicapp.repository.PlaylistRepository;
import lv.rgsl.generalmusicapp.repository.RoleRepository;
import lv.rgsl.generalmusicapp.repository.UserPreferenceRepository;
import lv.rgsl.generalmusicapp.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class DataInitializer {
    @Value("${app.demo-data.enabled:true}")
    private boolean demoDataEnabled;

    @Bean
    CommandLineRunner initData(RoleRepository roleRepository,
                               UserRepository userRepository,
                               PlaylistRepository playlistRepository,
                               UserPreferenceRepository userPreferenceRepository,
                               PasswordEncoder passwordEncoder) {
        return args -> {
            Role userRole = roleRepository.findByName("ROLE_USER")
                    .orElseGet(() -> roleRepository.save(new Role("ROLE_USER")));
            Role adminRole = roleRepository.findByName("ROLE_ADMIN")
                    .orElseGet(() -> roleRepository.save(new Role("ROLE_ADMIN")));

            if (!demoDataEnabled) {
                return;
            }

            if (!userRepository.existsByUsername("admin")) {
                AppUser admin = new AppUser();
                admin.setUsername("admin");
                admin.setEmail("admin@example.com");
                admin.setPasswordHash(passwordEncoder.encode("admin123"));
                admin.setRole(adminRole);
                userRepository.save(admin);
                createPreference(userPreferenceRepository, admin);
            }

            if (!userRepository.existsByUsername("user")) {
                AppUser demoUser = new AppUser();
                demoUser.setUsername("user");
                demoUser.setEmail("user@example.com");
                demoUser.setPasswordHash(passwordEncoder.encode("user123"));
                demoUser.setRole(userRole);
                userRepository.save(demoUser);
                createPreference(userPreferenceRepository, demoUser);

                Playlist playlist = new Playlist();
                playlist.setName("My first playlist");
                playlist.setDescription("A demo playlist created automatically.");
                playlist.setOwner(demoUser);
                playlistRepository.save(playlist);
            }
        };
    }

    private void createPreference(UserPreferenceRepository userPreferenceRepository, AppUser user) {
        UserPreference preference = new UserPreference();
        preference.setUser(user);
        userPreferenceRepository.save(preference);
    }
}
