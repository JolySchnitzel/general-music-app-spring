package lv.rgsl.generalmusicapp.controller;

import lv.rgsl.generalmusicapp.service.CurrentUserService;
import lv.rgsl.generalmusicapp.service.UserPreferenceService;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Exposes the signed-in user's interface theme to every view so the chosen
 * "light" / "dark" preference is actually applied (see fragments/head.html).
 */
@ControllerAdvice
public class GlobalModelAttributes {
    private final CurrentUserService currentUserService;
    private final UserPreferenceService userPreferenceService;

    public GlobalModelAttributes(CurrentUserService currentUserService,
                                 UserPreferenceService userPreferenceService) {
        this.currentUserService = currentUserService;
        this.userPreferenceService = userPreferenceService;
    }

    @ModelAttribute("appTheme")
    public String appTheme() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getPrincipal())) {
            return "light";
        }
        try {
            return userPreferenceService.findOrCreate(currentUserService.getCurrentUser()).getTheme();
        } catch (RuntimeException ex) {
            return "light";
        }
    }
}
