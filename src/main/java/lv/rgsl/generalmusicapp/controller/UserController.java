package lv.rgsl.generalmusicapp.controller;

import jakarta.validation.Valid;
import lv.rgsl.generalmusicapp.dto.PreferenceFormDto;
import lv.rgsl.generalmusicapp.model.SourcePlatform;
import lv.rgsl.generalmusicapp.service.CurrentUserService;
import lv.rgsl.generalmusicapp.service.Messages;
import lv.rgsl.generalmusicapp.service.UserPreferenceService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/profile")
public class UserController {
    private final CurrentUserService currentUserService;
    private final UserPreferenceService userPreferenceService;
    private final Messages messages;

    public UserController(CurrentUserService currentUserService,
                          UserPreferenceService userPreferenceService,
                          Messages messages) {
        this.currentUserService = currentUserService;
        this.userPreferenceService = userPreferenceService;
        this.messages = messages;
    }

    @GetMapping
    public String profile(Model model) {
        var user = currentUserService.getCurrentUser();
        var preference = userPreferenceService.findOrCreate(user);
        PreferenceFormDto dto = new PreferenceFormDto();
        dto.setLanguage(preference.getLanguage());
        dto.setTheme(preference.getTheme());
        dto.setDefaultSource(preference.getDefaultSource());
        model.addAttribute("user", user);
        model.addAttribute("preferenceFormDto", dto);
        model.addAttribute("sources", SourcePlatform.values());
        return "user/profile";
    }

    @PostMapping("/preferences")
    public String updatePreferences(@Valid @ModelAttribute PreferenceFormDto preferenceFormDto,
                                    BindingResult bindingResult,
                                    RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("error", messages.get("flash.preferences.error"));
            return "redirect:/profile";
        }
        var user = currentUserService.getCurrentUser();
        userPreferenceService.update(user, preferenceFormDto);
        redirectAttributes.addFlashAttribute("success", messages.get("flash.preferences.updated"));
        return "redirect:/profile?lang=" + preferenceFormDto.getLanguage();
    }
}
