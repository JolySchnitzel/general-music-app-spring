package lv.rgsl.generalmusicapp.controller;

import jakarta.validation.Valid;
import lv.rgsl.generalmusicapp.dto.PlaylistFormDto;
import lv.rgsl.generalmusicapp.service.CurrentUserService;
import lv.rgsl.generalmusicapp.service.Messages;
import lv.rgsl.generalmusicapp.service.PlaylistService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;

@Controller
@RequestMapping("/playlists")
public class PlaylistController {
    private final CurrentUserService currentUserService;
    private final PlaylistService playlistService;
    private final Messages messages;

    public PlaylistController(CurrentUserService currentUserService,
                              PlaylistService playlistService,
                              Messages messages) {
        this.currentUserService = currentUserService;
        this.playlistService = playlistService;
        this.messages = messages;
    }

    @GetMapping
    public String list(Model model) {
        var user = currentUserService.getCurrentUser();
        model.addAttribute("playlists", playlistService.findActivePlaylists(user));
        return "playlists/list";
    }

    @GetMapping("/new")
    public String createForm(Model model) {
        if (!model.containsAttribute("playlistFormDto")) {
            model.addAttribute("playlistFormDto", new PlaylistFormDto());
        }
        return "playlists/create";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("playlistFormDto") PlaylistFormDto dto,
                         BindingResult bindingResult,
                         @RequestParam(value = "coverImage", required = false) MultipartFile coverImage) {
        if (bindingResult.hasErrors()) {
            return "playlists/create";
        }

        var user = currentUserService.getCurrentUser();
        try {
            var playlist = playlistService.createPlaylist(user, dto, coverImage);
            return "redirect:/playlists/" + playlist.getId();
        } catch (IOException | IllegalArgumentException ex) {
            bindingResult.reject("coverImage", ex.getMessage());
            return "playlists/create";
        }
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        var user = currentUserService.getCurrentUser();
        model.addAttribute("playlist", playlistService.findOwnedActivePlaylist(id, user));
        return "playlists/detail";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        var user = currentUserService.getCurrentUser();
        var playlist = playlistService.findOwnedActivePlaylist(id, user);
        PlaylistFormDto dto = new PlaylistFormDto();
        dto.setName(playlist.getName());
        dto.setDescription(playlist.getDescription());
        model.addAttribute("playlist", playlist);
        model.addAttribute("playlistFormDto", dto);
        return "playlists/edit";
    }

    @PostMapping("/{id}/edit")
    public String update(@PathVariable Long id,
                         @Valid @ModelAttribute("playlistFormDto") PlaylistFormDto dto,
                         BindingResult bindingResult,
                         @RequestParam(value = "coverImage", required = false) MultipartFile coverImage,
                         @RequestParam(value = "removeCover", required = false, defaultValue = "false") boolean removeCover,
                         Model model) {
        var user = currentUserService.getCurrentUser();
        var playlist = playlistService.findOwnedActivePlaylist(id, user);

        if (bindingResult.hasErrors()) {
            model.addAttribute("playlist", playlist);
            return "playlists/edit";
        }

        try {
            playlistService.updatePlaylist(id, user, dto, coverImage, removeCover);
            return "redirect:/playlists/" + id;
        } catch (IOException | IllegalArgumentException ex) {
            bindingResult.reject("coverImage", ex.getMessage());
            model.addAttribute("playlist", playlist);
            return "playlists/edit";
        }
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id) {
        var user = currentUserService.getCurrentUser();
        playlistService.softDeletePlaylist(id, user);
        return "redirect:/playlists";
    }

    @PostMapping("/{playlistId}/tracks/{playlistTrackId}/remove")
    public String removeTrack(@PathVariable Long playlistId,
                              @PathVariable Long playlistTrackId,
                              RedirectAttributes redirectAttributes) {
        var user = currentUserService.getCurrentUser();
        try {
            playlistService.removeTrackFromPlaylist(user, playlistId, playlistTrackId);
            redirectAttributes.addFlashAttribute("success", messages.get("flash.track.removed"));
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/playlists/" + playlistId;
    }
}
