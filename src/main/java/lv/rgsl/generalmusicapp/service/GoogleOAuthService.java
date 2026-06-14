package lv.rgsl.generalmusicapp.service;

import com.fasterxml.jackson.databind.JsonNode;
import lv.rgsl.generalmusicapp.config.GoogleProperties;
import lv.rgsl.generalmusicapp.model.AppUser;
import lv.rgsl.generalmusicapp.model.LinkedAccount;
import lv.rgsl.generalmusicapp.model.SourcePlatform;
import lv.rgsl.generalmusicapp.repository.LinkedAccountRepository;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.LocalDateTime;
import java.util.Optional;

@Service
public class GoogleOAuthService {
    private static final String AUTHORIZE_URL = "https://accounts.google.com/o/oauth2/v2/auth";
    private static final String TOKEN_URL = "https://oauth2.googleapis.com/token";
    private static final String USERINFO_URL = "https://openidconnect.googleapis.com/v1/userinfo";

    private final GoogleProperties googleProperties;
    private final LinkedAccountRepository linkedAccountRepository;
    private final AuditLogService auditLogService;
    private final TokenProtectorService tokenProtectorService;
    private final RestTemplate restTemplate;

    public GoogleOAuthService(GoogleProperties googleProperties,
                              LinkedAccountRepository linkedAccountRepository,
                              AuditLogService auditLogService,
                              TokenProtectorService tokenProtectorService,
                              RestTemplate restTemplate) {
        this.googleProperties = googleProperties;
        this.linkedAccountRepository = linkedAccountRepository;
        this.auditLogService = auditLogService;
        this.tokenProtectorService = tokenProtectorService;
        this.restTemplate = restTemplate;
    }

    public boolean isConfigured() {
        return googleProperties.isConfigured();
    }

    public String buildAuthorizationUrl(String state) {
        if (!googleProperties.isConfigured()) {
            throw new IllegalStateException("Google is not configured. Add google.client-id and google.client-secret first.");
        }

        return UriComponentsBuilder.fromHttpUrl(AUTHORIZE_URL)
                .queryParam("client_id", googleProperties.getClientId())
                .queryParam("redirect_uri", googleProperties.getRedirectUri())
                .queryParam("response_type", "code")
                .queryParam("scope", googleProperties.getScopes() == null ? "" : googleProperties.getScopes())
                .queryParam("access_type", "offline")
                .queryParam("prompt", "consent")
                .queryParam("state", state)
                .build()
                .encode()
                .toUriString();
    }

    @Transactional
    public void linkWithAuthorizationCode(AppUser user, String code) {
        JsonNode tokenJson = requestToken(code);
        String accessToken = requiredText(tokenJson, "access_token");
        String newRefreshToken = tokenJson.path("refresh_token").asText("");
        int expiresIn = tokenJson.path("expires_in").asInt(3600);

        JsonNode profileJson = getCurrentGoogleProfile(accessToken);
        String googleUserId = profileJson.path("sub").asText("");
        String email = profileJson.path("email").asText("");
        String displayId = !email.isBlank() ? email : googleUserId;
        if (googleUserId.isBlank() && displayId.isBlank()) {
            throw new IllegalStateException("Google profile did not contain a usable user id or email.");
        }

        Optional<LinkedAccount> existing = linkedAccountRepository.findByUserAndService(user, SourcePlatform.YOUTUBE);
        LinkedAccount account = existing.orElseGet(LinkedAccount::new);

        String refreshTokenToStore = !newRefreshToken.isBlank()
                ? newRefreshToken
                : existing.map(LinkedAccount::getRefreshToken).orElse(null);

        account.setUser(user);
        account.setService(SourcePlatform.YOUTUBE);
        account.setExternalUserId(displayId);
        account.setAccessToken(tokenProtectorService.protect(accessToken));
        account.setRefreshToken(tokenProtectorService.protect(refreshTokenToStore));
        account.setAccessTokenExpiresAt(LocalDateTime.now().plusSeconds(Math.max(60, expiresIn - 60)));
        account.setLinkedAt(LocalDateTime.now());
        linkedAccountRepository.save(account);

        auditLogService.log(user, "ACCOUNT_LINKED", "Linked real Google/YouTube account: " + displayId);
    }

    public Optional<LinkedAccount> findYouTubeAccount(AppUser user) {
        return linkedAccountRepository.findByUserAndService(user, SourcePlatform.YOUTUBE);
    }

    @Transactional
    public String getValidAccessToken(AppUser user) {
        LinkedAccount account = linkedAccountRepository.findByUserAndService(user, SourcePlatform.YOUTUBE)
                .orElseThrow(() -> new IllegalStateException("Google/YouTube account is not linked."));

        LocalDateTime expiresAt = account.getAccessTokenExpiresAt();
        if (account.getAccessToken() != null && expiresAt != null && expiresAt.isAfter(LocalDateTime.now().plusSeconds(30))) {
            return tokenProtectorService.unprotect(account.getAccessToken());
        }

        return refreshAccessToken(account);
    }

    private String refreshAccessToken(LinkedAccount account) {
        if (account.getRefreshToken() == null || account.getRefreshToken().isBlank()) {
            throw new IllegalStateException("Google refresh token is missing. Unlink and link Google again; keep prompt=consent enabled.");
        }

        MultiValueMap<String, String> body = baseTokenBody();
        body.add("grant_type", "refresh_token");
        body.add("refresh_token", tokenProtectorService.unprotect(account.getRefreshToken()));

        JsonNode tokenJson = postTokenRequest(body, "Google token refresh failed");
        String accessToken = requiredText(tokenJson, "access_token");
        int expiresIn = tokenJson.path("expires_in").asInt(3600);

        account.setAccessToken(tokenProtectorService.protect(accessToken));
        if (tokenJson.hasNonNull("refresh_token") && !tokenJson.path("refresh_token").asText().isBlank()) {
            account.setRefreshToken(tokenProtectorService.protect(tokenJson.path("refresh_token").asText()));
        }
        account.setAccessTokenExpiresAt(LocalDateTime.now().plusSeconds(Math.max(60, expiresIn - 60)));
        linkedAccountRepository.save(account);
        return accessToken;
    }

    private JsonNode requestToken(String code) {
        MultiValueMap<String, String> body = baseTokenBody();
        body.add("grant_type", "authorization_code");
        body.add("code", code);
        body.add("redirect_uri", googleProperties.getRedirectUri());
        return postTokenRequest(body, "Google authorization-code exchange failed");
    }

    private MultiValueMap<String, String> baseTokenBody() {
        if (!googleProperties.isConfigured()) {
            throw new IllegalStateException("Google is not configured. Add google.client-id and google.client-secret first.");
        }
        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("client_id", googleProperties.getClientId());
        body.add("client_secret", googleProperties.getClientSecret());
        return body;
    }

    private JsonNode postTokenRequest(MultiValueMap<String, String> body, String errorPrefix) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        try {
            ResponseEntity<JsonNode> response = restTemplate.exchange(
                    TOKEN_URL,
                    HttpMethod.POST,
                    new HttpEntity<>(body, headers),
                    JsonNode.class
            );
            JsonNode json = response.getBody();
            if (json == null) {
                throw new IllegalStateException(errorPrefix + ": empty response.");
            }
            return json;
        } catch (HttpStatusCodeException ex) {
            throw new IllegalStateException(errorPrefix + ": " + ex.getStatusCode() + " " + ex.getResponseBodyAsString(), ex);
        }
    }

    private JsonNode getCurrentGoogleProfile(String accessToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        try {
            ResponseEntity<JsonNode> response = restTemplate.exchange(
                    USERINFO_URL,
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    JsonNode.class
            );
            JsonNode json = response.getBody();
            if (json == null) {
                throw new IllegalStateException("Google returned an empty profile response.");
            }
            return json;
        } catch (HttpStatusCodeException ex) {
            throw new IllegalStateException("Google profile request failed: " + ex.getStatusCode() + " " + ex.getResponseBodyAsString(), ex);
        }
    }

    private String requiredText(JsonNode json, String field) {
        if (!json.hasNonNull(field) || json.path(field).asText().isBlank()) {
            throw new IllegalStateException("Google response did not contain required field: " + field);
        }
        return json.path(field).asText();
    }
}
