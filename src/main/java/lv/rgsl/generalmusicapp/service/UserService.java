package lv.rgsl.generalmusicapp.service;

import lv.rgsl.generalmusicapp.dto.RegisterDto;
import lv.rgsl.generalmusicapp.model.AppUser;
import lv.rgsl.generalmusicapp.model.Role;
import lv.rgsl.generalmusicapp.model.UserPreference;
import lv.rgsl.generalmusicapp.repository.RoleRepository;
import lv.rgsl.generalmusicapp.repository.UserPreferenceRepository;
import lv.rgsl.generalmusicapp.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserPreferenceRepository userPreferenceRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogService auditLogService;
    private final Messages messages;

    public UserService(UserRepository userRepository,
                       RoleRepository roleRepository,
                       UserPreferenceRepository userPreferenceRepository,
                       PasswordEncoder passwordEncoder,
                       AuditLogService auditLogService,
                       Messages messages) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.userPreferenceRepository = userPreferenceRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditLogService = auditLogService;
        this.messages = messages;
    }

    @Transactional
    public AppUser register(RegisterDto dto) {
        String username = dto.getUsername().trim();
        String email = dto.getEmail().trim().toLowerCase();

        if (userRepository.existsByUsername(username)) {
            throw new IllegalArgumentException(messages.get("error.username.taken"));
        }
        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException(messages.get("error.email.registered"));
        }

        Role userRole = roleRepository.findByName("ROLE_USER")
                .orElseThrow(() -> new IllegalStateException("ROLE_USER does not exist"));

        AppUser user = new AppUser();
        user.setUsername(username);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(dto.getPassword()));
        user.setRole(userRole);
        AppUser saved = userRepository.save(user);

        UserPreference preference = new UserPreference();
        preference.setUser(saved);
        userPreferenceRepository.save(preference);

        auditLogService.log(saved, "REGISTERED", "User registered with username " + saved.getUsername());
        return saved;
    }
}
