package lv.rgsl.generalmusicapp.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lv.rgsl.generalmusicapp.service.CurrentUserService;
import lv.rgsl.generalmusicapp.service.GoogleOAuthService;
import lv.rgsl.generalmusicapp.service.LinkedAccountService;
import lv.rgsl.generalmusicapp.service.Messages;
import lv.rgsl.generalmusicapp.service.SpotifyOAuthService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.UUID;

@Controller
@RequestMapping("/accounts")
public class AccountController {
    private static final String SPOTIFY_STATE_SESSION_KEY = "SPOTIFY_OAUTH_STATE";
    private static final String GOOGLE_STATE_SESSION_KEY = "GOOGLE_OAUTH_STATE";

    private final CurrentUserService currentUserService;
    private final LinkedAccountService linkedAccountService;
    private final SpotifyOAuthService spotifyOAuthService;
    private final GoogleOAuthService googleOAuthService;
    private final Messages messages;

    public AccountController(CurrentUserService currentUserService,
                             LinkedAccountService linkedAccountService,
                             SpotifyOAuthService spotifyOAuthService,
                             GoogleOAuthService googleOAuthService,
                             Messages messages) {
        this.currentUserService = currentUserService;
        this.linkedAccountService = linkedAccountService;
        this.spotifyOAuthService = spotifyOAuthService;
        this.googleOAuthService = googleOAuthService;
        this.messages = messages;
    }

    @GetMapping
    public String accounts(Model model) {
        var user = currentUserService.getCurrentUser();
        model.addAttribute("accounts", linkedAccountService.findForUser(user));
        model.addAttribute("spotifyConfigured", spotifyOAuthService.isConfigured());
        model.addAttribute("googleConfigured", googleOAuthService.isConfigured());
        return "accounts/index";
    }

    @GetMapping("/spotify/start")
    public String startSpotifyLink(HttpServletRequest request, RedirectAttributes redirectAttributes) {
        if (!spotifyOAuthService.isConfigured()) {
            redirectAttributes.addFlashAttribute("error", messages.get("flash.spotify.notConfigured"));
            return "redirect:/accounts";
        }
        String state = UUID.randomUUID().toString();
        request.getSession(true).setAttribute(SPOTIFY_STATE_SESSION_KEY, state);
        return "redirect:" + spotifyOAuthService.buildAuthorizationUrl(state);
    }

    @GetMapping("/spotify/callback")
    public String spotifyCallback(@RequestParam(required = false) String code,
                                  @RequestParam(required = false) String state,
                                  @RequestParam(required = false) String error,
                                  HttpSession session,
                                  RedirectAttributes redirectAttributes) {
        if (error != null && !error.isBlank()) {
            redirectAttributes.addFlashAttribute("error", messages.get("flash.spotify.cancelled", error));
            return "redirect:/accounts";
        }

        Object expectedState = session.getAttribute(SPOTIFY_STATE_SESSION_KEY);
        session.removeAttribute(SPOTIFY_STATE_SESSION_KEY);
        if (expectedState == null || state == null || !expectedState.toString().equals(state)) {
            redirectAttributes.addFlashAttribute("error", messages.get("flash.spotify.invalidState"));
            return "redirect:/accounts";
        }

        if (code == null || code.isBlank()) {
            redirectAttributes.addFlashAttribute("error", messages.get("flash.spotify.noCode"));
            return "redirect:/accounts";
        }

        try {
            var user = currentUserService.getCurrentUser();
            spotifyOAuthService.linkWithAuthorizationCode(user, code);
            redirectAttributes.addFlashAttribute("success", messages.get("flash.spotify.linked"));
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/accounts";
    }

    @GetMapping("/google/start")
    public String startGoogleLink(HttpServletRequest request, RedirectAttributes redirectAttributes) {
        if (!googleOAuthService.isConfigured()) {
            redirectAttributes.addFlashAttribute("error", messages.get("flash.google.notConfigured"));
            return "redirect:/accounts";
        }
        String state = UUID.randomUUID().toString();
        request.getSession(true).setAttribute(GOOGLE_STATE_SESSION_KEY, state);
        return "redirect:" + googleOAuthService.buildAuthorizationUrl(state);
    }

    @GetMapping("/google/callback")
    public String googleCallback(@RequestParam(required = false) String code,
                                 @RequestParam(required = false) String state,
                                 @RequestParam(required = false) String error,
                                 HttpSession session,
                                 RedirectAttributes redirectAttributes) {
        if (error != null && !error.isBlank()) {
            redirectAttributes.addFlashAttribute("error", messages.get("flash.google.cancelled", error));
            return "redirect:/accounts";
        }

        Object expectedState = session.getAttribute(GOOGLE_STATE_SESSION_KEY);
        session.removeAttribute(GOOGLE_STATE_SESSION_KEY);
        if (expectedState == null || state == null || !expectedState.toString().equals(state)) {
            redirectAttributes.addFlashAttribute("error", messages.get("flash.google.invalidState"));
            return "redirect:/accounts";
        }

        if (code == null || code.isBlank()) {
            redirectAttributes.addFlashAttribute("error", messages.get("flash.google.noCode"));
            return "redirect:/accounts";
        }

        try {
            var user = currentUserService.getCurrentUser();
            googleOAuthService.linkWithAuthorizationCode(user, code);
            redirectAttributes.addFlashAttribute("success", messages.get("flash.google.linked"));
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/accounts";
    }


    @PostMapping("/{id}/unlink")
    public String unlink(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        var user = currentUserService.getCurrentUser();
        try {
            linkedAccountService.unlink(user, id);
            redirectAttributes.addFlashAttribute("success", messages.get("flash.account.unlinked"));
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/accounts";
    }
}
