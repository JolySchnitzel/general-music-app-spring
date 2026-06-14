package lv.rgsl.generalmusicapp.service;

import lv.rgsl.generalmusicapp.dto.PreferenceFormDto;
import lv.rgsl.generalmusicapp.model.AppUser;
import lv.rgsl.generalmusicapp.model.UserPreference;
import lv.rgsl.generalmusicapp.repository.UserPreferenceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Service
public class UserPreferenceService {
    private static final Set<String> ALLOWED_LANGUAGES = Set.of("en", "lv");
    private static final Set<String> ALLOWED_THEMES = Set.of("light", "dark");

    private final UserPreferenceRepository userPreferenceRepository;
    private final AuditLogService auditLogService;

    public UserPreferenceService(UserPreferenceRepository userPreferenceRepository, AuditLogService auditLogService) {
        this.userPreferenceRepository = userPreferenceRepository;
        this.auditLogService = auditLogService;
    }

    public UserPreference findOrCreate(AppUser user) {
        return userPreferenceRepository.findByUser(user).orElseGet(() -> {
            UserPreference preference = new UserPreference();
            preference.setUser(user);
            return userPreferenceRepository.save(preference);
        });
    }

    @Transactional
    public void update(AppUser user, PreferenceFormDto dto) {
        String language = ALLOWED_LANGUAGES.contains(dto.getLanguage()) ? dto.getLanguage() : "en";
        String theme = ALLOWED_THEMES.contains(dto.getTheme()) ? dto.getTheme() : "light";

        UserPreference preference = findOrCreate(user);
        preference.setLanguage(language);
        preference.setTheme(theme);
        preference.setDefaultSource(dto.getDefaultSource());
        userPreferenceRepository.save(preference);
        auditLogService.log(user, "PREFERENCES_UPDATED", "Updated user preferences");
    }
}
