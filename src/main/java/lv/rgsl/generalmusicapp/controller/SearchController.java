package lv.rgsl.generalmusicapp.controller;

import jakarta.validation.Valid;
import lv.rgsl.generalmusicapp.dto.AddTrackToPlaylistDto;
import lv.rgsl.generalmusicapp.dto.TrackSearchResultDto;
import lv.rgsl.generalmusicapp.model.SourcePlatform;
import lv.rgsl.generalmusicapp.service.CurrentUserService;
import lv.rgsl.generalmusicapp.service.Messages;
import lv.rgsl.generalmusicapp.service.MusicSearchService;
import lv.rgsl.generalmusicapp.service.PlaylistService;
import lv.rgsl.generalmusicapp.service.UserPreferenceService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;

@Controller
@RequestMapping("/search")
public class SearchController {
    private static final SourcePlatform[] SEARCHABLE_SOURCES = {SourcePlatform.SPOTIFY, SourcePlatform.YOUTUBE};

    private final MusicSearchService musicSearchService;
    private final PlaylistService playlistService;
    private final CurrentUserService currentUserService;
    private final UserPreferenceService userPreferenceService;
    private final Messages messages;

    public SearchController(MusicSearchService musicSearchService,
                            PlaylistService playlistService,
                            CurrentUserService currentUserService,
                            UserPreferenceService userPreferenceService,
                            Messages messages) {
        this.musicSearchService = musicSearchService;
        this.playlistService = playlistService;
        this.currentUserService = currentUserService;
        this.userPreferenceService = userPreferenceService;
        this.messages = messages;
    }

    @GetMapping
    public String search(@RequestParam(required = false) String q,
                         @RequestParam(required = false) SourcePlatform source,
                         Model model) {
        var user = currentUserService.getCurrentUser();
        String query = q == null ? "" : q.trim();
        List<TrackSearchResultDto> results = List.of();

        if (!query.isBlank()) {
            try {
                results = musicSearchService.search(query, source);
            } catch (RuntimeException ex) {
                model.addAttribute("error", messages.get("flash.search.failed"));
            }
        }

        // On the first visit (no query yet, no source picked), preselect the
        // user's preferred default source in the dropdown.
        SourcePlatform selectedSource = source;
        if (selectedSource == null && q == null) {
            selectedSource = userPreferenceService.findOrCreate(user).getDefaultSource();
        }

        model.addAttribute("q", query);
        model.addAttribute("source", selectedSource);
        model.addAttribute("sources", SEARCHABLE_SOURCES);
        model.addAttribute("playlists", playlistService.findActivePlaylists(user));
        model.addAttribute("results", results);
        return "search/index";
    }

    @PostMapping("/add")
    public String addToPlaylist(@Valid @ModelAttribute AddTrackToPlaylistDto dto,
                                BindingResult bindingResult,
                                @RequestParam(required = false) String returnQuery,
                                @RequestParam(required = false) SourcePlatform returnSource,
                                RedirectAttributes redirectAttributes) {
        var user = currentUserService.getCurrentUser();
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("error", messages.get("flash.track.addError"));
            return redirectToSearch(returnQuery, returnSource);
        }
        try {
            playlistService.addTrackToPlaylist(user, dto);
            redirectAttributes.addFlashAttribute("success", messages.get("flash.track.added"));
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return redirectToSearch(returnQuery, returnSource);
    }

    private String redirectToSearch(String q, SourcePlatform source) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromPath("/search");
        if (q != null && !q.isBlank()) {
            builder.queryParam("q", q.trim());
        }
        if (source != null) {
            builder.queryParam("source", source.name());
        }
        return "redirect:" + builder.build().encode().toUriString();
    }
}
