package lv.rgsl.generalmusicapp.controller;

import lv.rgsl.generalmusicapp.repository.UserRepository;
import lv.rgsl.generalmusicapp.service.AuditLogService;
import lv.rgsl.generalmusicapp.service.CurrentUserService;
import lv.rgsl.generalmusicapp.service.Messages;
import lv.rgsl.generalmusicapp.service.PlaylistService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin")
public class AdminController {
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;
    private final PlaylistService playlistService;
    private final CurrentUserService currentUserService;
    private final Messages messages;

    public AdminController(UserRepository userRepository,
                           AuditLogService auditLogService,
                           PlaylistService playlistService,
                           CurrentUserService currentUserService,
                           Messages messages) {
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
        this.playlistService = playlistService;
        this.currentUserService = currentUserService;
        this.messages = messages;
    }

    @GetMapping
    public String adminHome() {
        return "admin/index";
    }

    @GetMapping("/users")
    public String users(Model model) {
        model.addAttribute("users", userRepository.findAll());
        return "admin/users";
    }

    @GetMapping("/audit-logs")
    public String auditLogs(Model model) {
        model.addAttribute("logs", auditLogService.latestLogs());
        return "admin/audit-logs";
    }

    @GetMapping("/deleted-playlists")
    public String deletedPlaylists(Model model) {
        model.addAttribute("playlists", playlistService.findDeletedPlaylists());
        return "admin/deleted-playlists";
    }

    @PostMapping("/playlists/{id}/restore")
    public String restorePlaylist(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        var admin = currentUserService.getCurrentUser();
        playlistService.restorePlaylist(id, admin);
        redirectAttributes.addFlashAttribute("success", messages.get("flash.playlist.restored"));
        return "redirect:/admin/deleted-playlists";
    }
}
