package lv.rgsl.generalmusicapp.controller;

import lv.rgsl.generalmusicapp.service.CurrentUserService;
import lv.rgsl.generalmusicapp.service.SpotifyOAuthService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/player")
public class PlayerController {
    private final CurrentUserService currentUserService;
    private final SpotifyOAuthService spotifyOAuthService;

    public PlayerController(CurrentUserService currentUserService, SpotifyOAuthService spotifyOAuthService) {
        this.currentUserService = currentUserService;
        this.spotifyOAuthService = spotifyOAuthService;
    }

    @GetMapping("/spotify-token")
    public ResponseEntity<Map<String, String>> spotifyToken() {
        try {
            var user = currentUserService.getCurrentUser();
            String token = spotifyOAuthService.getValidAccessToken(user);
            return ResponseEntity.ok(Map.of("accessToken", token));
        } catch (RuntimeException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }
}
