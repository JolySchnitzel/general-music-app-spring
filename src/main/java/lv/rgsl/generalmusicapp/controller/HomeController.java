package lv.rgsl.generalmusicapp.controller;

import lv.rgsl.generalmusicapp.service.CurrentUserService;
import lv.rgsl.generalmusicapp.service.PlaylistService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {
    private final CurrentUserService currentUserService;
    private final PlaylistService playlistService;

    public HomeController(CurrentUserService currentUserService, PlaylistService playlistService) {
        this.currentUserService = currentUserService;
        this.playlistService = playlistService;
    }

    @GetMapping("/")
    public String index() {
        return "index";
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        var user = currentUserService.getCurrentUser();
        model.addAttribute("user", user);
        model.addAttribute("playlists", playlistService.findActivePlaylists(user));
        return "dashboard";
    }
}
