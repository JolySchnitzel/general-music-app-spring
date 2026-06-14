package lv.rgsl.generalmusicapp.service;

import com.fasterxml.jackson.databind.JsonNode;
import lv.rgsl.generalmusicapp.config.SpotifyProperties;
import lv.rgsl.generalmusicapp.model.AppUser;
import lv.rgsl.generalmusicapp.model.LinkedAccount;
import lv.rgsl.generalmusicapp.model.SourcePlatform;
import lv.rgsl.generalmusicapp.repository.LinkedAccountRepository;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Optional;

@Service
public class SpotifyOAuthService {
    private static final String AUTHORIZE_URL = "https://accounts.spotify.com/authorize";
    private static final String TOKEN_URL = "https://accounts.spotify.com/api/token";
    private static final String PROFILE_URL = "https://api.spotify.com/v1/me";

    private final SpotifyProperties spotifyProperties;
    private final LinkedAccountRepository linkedAccountRepository;
    private final AuditLogService auditLogService;
    private final TokenProtectorService tokenProtectorService;
    private final RestTemplate restTemplate;

    public SpotifyOAuthService(SpotifyProperties spotifyProperties,
                               LinkedAccountRepository linkedAccountRepository,
                               AuditLogService auditLogService,
                               TokenProtectorService tokenProtectorService,
                               RestTemplate restTemplate) {
        this.spotifyProperties = spotifyProperties;
        this.linkedAccountRepository = linkedAccountRepository;
        this.auditLogService = auditLogService;
        this.tokenProtectorService = tokenProtectorService;
        this.restTemplate = restTemplate;
    }

    public boolean isConfigured() {
        return spotifyProperties.isConfigured();
    }

    public String buildAuthorizationUrl(String state) {
        if (!spotifyProperties.isConfigured()) {
            throw new IllegalStateException("Spotify is not configured. Add spotify.client-id and spotify.client-secret first.");
        }
        return UriComponentsBuilder.fromHttpUrl(AUTHORIZE_URL)
                .queryParam("client_id", spotifyProperties.getClientId())
                .queryParam("response_type", "code")
                .queryParam("redirect_uri", spotifyProperties.getRedirectUri())
                .queryParam("scope", spotifyProperties.getScopes() == null ? "" : spotifyProperties.getScopes())
                .queryParam("state", state)
                .queryParam("show_dialog", "true")
                .build()
                .encode()
                .toUriString();
    }

    @Transactional
    public void linkWithAuthorizationCode(AppUser user, String code) {
        JsonNode tokenJson = requestToken(code);
        String accessToken = requiredText(tokenJson, "access_token");
        String refreshToken = requiredText(tokenJson, "refresh_token");
        int expiresIn = tokenJson.path("expires_in").asInt(3600);

        JsonNode profileJson = getCurrentSpotifyProfile(accessToken);
        String spotifyUserId = requiredText(profileJson, "id");

        LinkedAccount account = linkedAccountRepository
                .findByUserAndService(user, SourcePlatform.SPOTIFY)
                .orElseGet(LinkedAccount::new);

        account.setUser(user);
        account.setService(SourcePlatform.SPOTIFY);
        account.setExternalUserId(spotifyUserId);
        account.setAccessToken(tokenProtectorService.protect(accessToken));
        account.setRefreshToken(tokenProtectorService.protect(refreshToken));
        account.setAccessTokenExpiresAt(LocalDateTime.now().plusSeconds(Math.max(60, expiresIn - 60)));
        account.setLinkedAt(LocalDateTime.now());
        linkedAccountRepository.save(account);

        auditLogService.log(user, "ACCOUNT_LINKED", "Linked real Spotify account: " + spotifyUserId);
    }

    public Optional<LinkedAccount> findSpotifyAccount(AppUser user) {
        return linkedAccountRepository.findByUserAndService(user, SourcePlatform.SPOTIFY);
    }

    @Transactional
    public String getValidAccessToken(AppUser user) {
        LinkedAccount account = linkedAccountRepository.findByUserAndService(user, SourcePlatform.SPOTIFY)
                .orElseThrow(() -> new IllegalStateException("Spotify account is not linked."));

        LocalDateTime expiresAt = account.getAccessTokenExpiresAt();
        if (account.getAccessToken() != null && expiresAt != null && expiresAt.isAfter(LocalDateTime.now().plusSeconds(30))) {
            return tokenProtectorService.unprotect(account.getAccessToken());
        }

        return refreshAccessToken(account);
    }

    private String refreshAccessToken(LinkedAccount account) {
        if (account.getRefreshToken() == null || account.getRefreshToken().isBlank()) {
            throw new IllegalStateException("Spotify refresh token is missing. Unlink and link Spotify again.");
        }

        HttpHeaders headers = tokenHeaders();
        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("grant_type", "refresh_token");
        body.add("refresh_token", tokenProtectorService.unprotect(account.getRefreshToken()));

        ResponseEntity<JsonNode> response = restTemplate.exchange(
                TOKEN_URL,
                HttpMethod.POST,
                new HttpEntity<>(body, headers),
                JsonNode.class
        );

        JsonNode tokenJson = response.getBody();
        if (tokenJson == null) {
            throw new IllegalStateException("Spotify returned an empty token-refresh response.");
        }

        String accessToken = requiredText(tokenJson, "access_token");
        int expiresIn = tokenJson.path("expires_in").asInt(3600);
        account.setAccessToken(tokenProtectorService.protect(accessToken));
        if (tokenJson.hasNonNull("refresh_token")) {
            account.setRefreshToken(tokenProtectorService.protect(tokenJson.path("refresh_token").asText()));
        }
        account.setAccessTokenExpiresAt(LocalDateTime.now().plusSeconds(Math.max(60, expiresIn - 60)));
        linkedAccountRepository.save(account);
        return accessToken;
    }

    private JsonNode requestToken(String code) {
        HttpHeaders headers = tokenHeaders();
        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("grant_type", "authorization_code");
        body.add("code", code);
        body.add("redirect_uri", spotifyProperties.getRedirectUri());

        ResponseEntity<JsonNode> response = restTemplate.exchange(
                TOKEN_URL,
                HttpMethod.POST,
                new HttpEntity<>(body, headers),
                JsonNode.class
        );

        JsonNode json = response.getBody();
        if (json == null) {
            throw new IllegalStateException("Spotify returned an empty token response.");
        }
        return json;
    }

    private JsonNode getCurrentSpotifyProfile(String accessToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        ResponseEntity<JsonNode> response = restTemplate.exchange(
                PROFILE_URL,
                HttpMethod.GET,
                new HttpEntity<>(headers),
                JsonNode.class
        );
        JsonNode json = response.getBody();
        if (json == null) {
            throw new IllegalStateException("Spotify returned an empty profile response.");
        }
        return json;
    }

    private HttpHeaders tokenHeaders() {
        if (!spotifyProperties.isConfigured()) {
            throw new IllegalStateException("Spotify is not configured. Add spotify.client-id and spotify.client-secret first.");
        }
        String rawCredentials = spotifyProperties.getClientId() + ":" + spotifyProperties.getClientSecret();
        String encodedCredentials = Base64.getEncoder().encodeToString(rawCredentials.getBytes(StandardCharsets.UTF_8));

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        headers.set(HttpHeaders.AUTHORIZATION, "Basic " + encodedCredentials);
        return headers;
    }

    private String requiredText(JsonNode json, String field) {
        if (!json.hasNonNull(field) || json.path(field).asText().isBlank()) {
            throw new IllegalStateException("Spotify response did not contain required field: " + field);
        }
        return json.path(field).asText();
    }
}
