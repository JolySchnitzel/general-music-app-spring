package lv.rgsl.generalmusicapp.service;

import com.fasterxml.jackson.databind.JsonNode;
import lv.rgsl.generalmusicapp.dto.TrackSearchResultDto;
import lv.rgsl.generalmusicapp.model.SourcePlatform;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.HtmlUtils;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Component
public class YouTubeSearchProvider implements MusicSearchProvider {
    private static final String SEARCH_URL = "https://www.googleapis.com/youtube/v3/search";
    private static final String VIDEOS_URL = "https://www.googleapis.com/youtube/v3/videos";

    private final CurrentUserService currentUserService;
    private final GoogleOAuthService googleOAuthService;
    private final RestTemplate restTemplate;

    // Playback availability is region-dependent. Set youtube.region-code (env
    // YOUTUBE_REGION_CODE) to your own ISO country code so region-locked videos
    // aren't wrongly filtered out for you.
    private final String regionCode;

    public YouTubeSearchProvider(CurrentUserService currentUserService,
                                 GoogleOAuthService googleOAuthService,
                                 RestTemplate restTemplate,
                                 @Value("${youtube.region-code:LV}") String regionCode) {
        this.currentUserService = currentUserService;
        this.googleOAuthService = googleOAuthService;
        this.restTemplate = restTemplate;
        this.regionCode = regionCode;
    }

    @Override
    public SourcePlatform getSourcePlatform() {
        return SourcePlatform.YOUTUBE;
    }

    @Override
    public List<TrackSearchResultDto> search(String query) {
        if (query == null || query.isBlank()) {
            return List.of();
        }

        var user = currentUserService.getCurrentUser();
        if (googleOAuthService.findYouTubeAccount(user).isEmpty()) {
            return List.of();
        }

        String accessToken = googleOAuthService.getValidAccessToken(user);
        return searchWithToken(query, accessToken);
    }

    private List<TrackSearchResultDto> searchWithToken(String query, String accessToken) {
        String url = UriComponentsBuilder.fromHttpUrl(SEARCH_URL)
                .queryParam("part", "snippet")
                .queryParam("q", query.trim())
                .queryParam("type", "video")
                // Music category only, so results are songs rather than interviews,
                // reactions, performance clips, etc.
                .queryParam("videoCategoryId", "10")
                // Only videos the owner allows to be embedded and played off-site.
                .queryParam("videoEmbeddable", "true")
                .queryParam("videoSyndicated", "true")
                .queryParam("regionCode", regionCode)
                // Pull the maximum pool so enough survive the embeddable re-check below.
                .queryParam("maxResults", 50)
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

            List<TrackSearchResultDto> results = parseVideoResults(json);
            return keepOnlyReallyEmbeddableResults(results, accessToken);
        } catch (HttpStatusCodeException ex) {
            throw new IllegalStateException(
                    "YouTube search failed: " + ex.getStatusCode() + " " + ex.getResponseBodyAsString(),
                    ex
            );
        }
    }

    private List<TrackSearchResultDto> parseVideoResults(JsonNode json) {
        JsonNode items = json.path("items");
        if (!items.isArray()) {
            return List.of();
        }

        List<TrackSearchResultDto> results = new ArrayList<>();
        for (JsonNode item : items) {
            String videoId = item.path("id").path("videoId").asText("");
            JsonNode snippet = item.path("snippet");
            // YouTube returns titles HTML-escaped (e.g. &quot;, &amp;, &#39;);
            // decode them so they display as real characters, not entities.
            String title = HtmlUtils.htmlUnescape(snippet.path("title").asText("Unknown YouTube title"));
            String artistOrChannel = HtmlUtils.htmlUnescape(snippet.path("channelTitle").asText("YouTube"));
            String imageUrl = readThumbnail(snippet.path("thumbnails"));

            if (!videoId.isBlank()) {
                results.add(new TrackSearchResultDto(
                        title,
                        artistOrChannel,
                        SourcePlatform.YOUTUBE,
                        videoId,
                        "https://www.youtube.com/watch?v=" + videoId,
                        imageUrl
                ));
            }
        }

        return results;
    }

    private List<TrackSearchResultDto> keepOnlyReallyEmbeddableResults(List<TrackSearchResultDto> results,
                                                                       String accessToken) {
        if (results == null || results.isEmpty()) {
            return List.of();
        }

        List<String> videoIds = new ArrayList<>();
        for (TrackSearchResultDto result : results) {
            String id = result.getExternalTrackId();
            if (id != null && !id.isBlank()) {
                videoIds.add(id);
            }
        }

        Set<String> allowedIds = getReallyEmbeddableVideoIds(videoIds, accessToken);

        List<TrackSearchResultDto> filtered = new ArrayList<>();
        for (TrackSearchResultDto result : results) {
            if (allowedIds.contains(result.getExternalTrackId())) {
                filtered.add(result);
            }
        }

        return filtered;
    }

    private Set<String> getReallyEmbeddableVideoIds(List<String> videoIds, String accessToken) {
        if (videoIds == null || videoIds.isEmpty()) {
            return Set.of();
        }

        String ids = String.join(",", videoIds);

        String url = UriComponentsBuilder.fromHttpUrl(VIDEOS_URL)
                .queryParam("part", "status,contentDetails")
                .queryParam("id", ids)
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
                return Set.of();
            }

            JsonNode items = json.path("items");
            if (!items.isArray()) {
                return Set.of();
            }

            Set<String> allowedIds = new HashSet<>();
            for (JsonNode item : items) {
                String id = item.path("id").asText("");
                JsonNode status = item.path("status");
                JsonNode contentDetails = item.path("contentDetails");

                boolean embeddable = status.path("embeddable").asBoolean(false);
                boolean privateVideo = "private".equalsIgnoreCase(status.path("privacyStatus").asText(""));
                boolean regionAllowed = isRegionAllowed(contentDetails.path("regionRestriction"), regionCode);

                if (!id.isBlank() && embeddable && !privateVideo && regionAllowed) {
                    allowedIds.add(id);
                }
            }

            return allowedIds;
        } catch (HttpStatusCodeException ex) {
            throw new IllegalStateException(
                    "YouTube video verification failed: " + ex.getStatusCode() + " " + ex.getResponseBodyAsString(),
                    ex
            );
        }
    }

    private boolean isRegionAllowed(JsonNode regionRestriction, String regionCode) {
        if (regionRestriction == null || regionRestriction.isMissingNode() || regionRestriction.isNull()) {
            return true;
        }

        JsonNode blocked = regionRestriction.path("blocked");
        if (blocked.isArray() && containsRegion(blocked, regionCode)) {
            return false;
        }

        JsonNode allowed = regionRestriction.path("allowed");
        if (allowed.isArray()) {
            return containsRegion(allowed, regionCode);
        }

        return true;
    }

    private boolean containsRegion(JsonNode regions, String regionCode) {
        if (regions == null || !regions.isArray() || regionCode == null) {
            return false;
        }

        for (JsonNode region : regions) {
            if (regionCode.equalsIgnoreCase(region.asText(""))) {
                return true;
            }
        }

        return false;
    }

    private String readThumbnail(JsonNode thumbnails) {
        String high = thumbnails.path("high").path("url").asText("");
        if (!high.isBlank()) {
            return high;
        }

        String medium = thumbnails.path("medium").path("url").asText("");
        if (!medium.isBlank()) {
            return medium;
        }

        String defaultThumbnail = thumbnails.path("default").path("url").asText("");
        return defaultThumbnail.isBlank() ? "/images/album-placeholder.svg" : defaultThumbnail;
    }
}
