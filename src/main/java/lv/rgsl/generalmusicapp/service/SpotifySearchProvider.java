package lv.rgsl.generalmusicapp.service;

import com.fasterxml.jackson.databind.JsonNode;
import lv.rgsl.generalmusicapp.dto.TrackSearchResultDto;
import lv.rgsl.generalmusicapp.model.SourcePlatform;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

@Component
public class SpotifySearchProvider implements MusicSearchProvider {
    private static final String SEARCH_URL = "https://api.spotify.com/v1/search";

    private final CurrentUserService currentUserService;
    private final SpotifyOAuthService spotifyOAuthService;
    private final RestTemplate restTemplate;

    public SpotifySearchProvider(CurrentUserService currentUserService,
                                 SpotifyOAuthService spotifyOAuthService,
                                 RestTemplate restTemplate) {
        this.currentUserService = currentUserService;
        this.spotifyOAuthService = spotifyOAuthService;
        this.restTemplate = restTemplate;
    }

    @Override
    public SourcePlatform getSourcePlatform() {
        return SourcePlatform.SPOTIFY;
    }

    @Override
    public List<TrackSearchResultDto> search(String query) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        var user = currentUserService.getCurrentUser();
        if (spotifyOAuthService.findSpotifyAccount(user).isEmpty()) {
            return List.of();
        }

        String accessToken = spotifyOAuthService.getValidAccessToken(user);
        return searchWithToken(query, accessToken);
    }

    private List<TrackSearchResultDto> searchWithToken(String query, String accessToken) {
        String url = UriComponentsBuilder.fromHttpUrl(SEARCH_URL)
                .queryParam("q", query)
                .queryParam("type", "track")
                .queryParam("limit", 10)
                .build()
                .encode()
                .toUriString();

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);

        try {
            ResponseEntity<JsonNode> response = restTemplate.exchange(
                    url,
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    JsonNode.class
            );
            JsonNode json = response.getBody();
            if (json == null) {
                return List.of();
            }
            return parseTrackResults(json);
        } catch (HttpStatusCodeException ex) {
            throw new IllegalStateException("Spotify search failed: " + ex.getStatusCode() + " " + ex.getResponseBodyAsString(), ex);
        }
    }

    private List<TrackSearchResultDto> parseTrackResults(JsonNode json) {
        JsonNode items = json.path("tracks").path("items");
        if (!items.isArray()) {
            return List.of();
        }

        List<TrackSearchResultDto> results = new ArrayList<>();
        for (JsonNode item : items) {
            String id = item.path("id").asText("");
            String title = item.path("name").asText("Unknown title");
            String artist = readArtists(item.path("artists"));
            String externalUrl = item.path("external_urls").path("spotify").asText("https://open.spotify.com/");
            String imageUrl = readAlbumImage(item.path("album").path("images"));

            if (!id.isBlank()) {
                results.add(new TrackSearchResultDto(title, artist, SourcePlatform.SPOTIFY, id, externalUrl, imageUrl));
            }
        }
        return results;
    }

    private String readArtists(JsonNode artistsNode) {
        if (!artistsNode.isArray()) {
            return "Unknown artist";
        }
        String artists = StreamSupport.stream(artistsNode.spliterator(), false)
                .map(node -> node.path("name").asText())
                .filter(name -> !name.isBlank())
                .collect(Collectors.joining(", "));
        return artists.isBlank() ? "Unknown artist" : artists;
    }

    private String readAlbumImage(JsonNode imagesNode) {
        if (!imagesNode.isArray() || imagesNode.isEmpty()) {
            return "/images/album-placeholder.svg";
        }
        return imagesNode.get(0).path("url").asText("/images/album-placeholder.svg");
    }
}
