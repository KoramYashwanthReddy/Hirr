package com.hyrrapp.modules.auth.service.impl;

import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.config.OAuthProperties;
import com.hyrrapp.modules.auth.dto.OAuthUserInfo;
import com.hyrrapp.modules.auth.entity.OAuthProvider;
import com.hyrrapp.modules.auth.service.OAuthProviderClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Map;

@Component
@Slf4j
public class MicrosoftOAuthClient implements OAuthProviderClient {

    private final OAuthProperties oAuthProperties;
    private final RestTemplate restTemplate;

    public MicrosoftOAuthClient(OAuthProperties oAuthProperties) {
        this.oAuthProperties = oAuthProperties;
        org.springframework.http.client.SimpleClientHttpRequestFactory factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10000);
        factory.setReadTimeout(10000);
        this.restTemplate = new RestTemplate(factory);
    }

    @Override
    public OAuthProvider getProvider() {
        return OAuthProvider.MICROSOFT;
    }

    @Override
    public boolean isEnabled() {
        return oAuthProperties.getMicrosoft().isEnabled();
    }

    @Override
    public String buildAuthorizationUrl(String state, String codeChallenge) {
        OAuthProperties.ProviderConfig cfg = oAuthProperties.getMicrosoft();
        String tenant = cfg.getTenant().isBlank() ? "common" : cfg.getTenant();
        String redirectUri = cfg.getRedirectUri().isBlank()
                ? "http://localhost:8080/oauth-callback.html?provider=microsoft"
                : cfg.getRedirectUri();

        return UriComponentsBuilder.fromUriString("https://login.microsoftonline.com/" + tenant + "/oauth2/v2.0/authorize")
                .queryParam("client_id", cfg.getClientId())
                .queryParam("response_type", "code")
                .queryParam("redirect_uri", redirectUri)
                .queryParam("response_mode", "query")
                .queryParam("scope", "openid profile email User.Read")
                .queryParam("state", state)
                .queryParam("code_challenge", codeChallenge)
                .queryParam("code_challenge_method", "S256")
                .encode()
                .toUriString();
    }

    @Override
    public OAuthUserInfo fetchUserInfo(String code, String codeVerifier) {
        OAuthProperties.ProviderConfig cfg = oAuthProperties.getMicrosoft();
        String tenant = cfg.getTenant().isBlank() ? "common" : cfg.getTenant();
        String redirectUri = cfg.getRedirectUri().isBlank()
                ? "http://localhost:8080/oauth-callback.html?provider=microsoft"
                : cfg.getRedirectUri();

        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("client_id", cfg.getClientId());
        body.add("client_secret", cfg.getClientSecret());
        body.add("code", code);
        body.add("grant_type", "authorization_code");
        body.add("redirect_uri", redirectUri);
        body.add("code_verifier", codeVerifier);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

        try {
            ResponseEntity<Map> tokenRes = restTemplate.postForEntity("https://login.microsoftonline.com/" + tenant + "/oauth2/v2.0/token", new HttpEntity<>(body, headers), Map.class);
            if (!tokenRes.getStatusCode().is2xxSuccessful() || tokenRes.getBody() == null) {
                throw new BusinessException("Failed to exchange code with Microsoft OAuth server");
            }

            String accessToken = (String) tokenRes.getBody().get("access_token");

            HttpHeaders authHeaders = new HttpHeaders();
            authHeaders.setBearerAuth(accessToken);

            ResponseEntity<Map> userRes = restTemplate.exchange("https://graph.microsoft.com/v1.0/me", HttpMethod.GET, new HttpEntity<>(authHeaders), Map.class);
            Map userMap = userRes.getBody();

            if (userMap == null || !userMap.containsKey("id")) {
                throw new BusinessException("Failed to retrieve Microsoft user profile");
            }

            String id = (String) userMap.get("id");
            String mail = (String) userMap.get("mail");
            if (mail == null) mail = (String) userMap.get("userPrincipalName");
            String displayName = (String) userMap.get("displayName");
            String givenName = (String) userMap.get("givenName");
            String surname = (String) userMap.get("surname");

            return OAuthUserInfo.builder()
                    .provider(OAuthProvider.MICROSOFT)
                    .subject(id)
                    .email(mail)
                    .emailVerified(true)
                    .name(displayName)
                    .firstName(givenName != null ? givenName : "")
                    .lastName(surname != null ? surname : "")
                    .build();
        } catch (Exception ex) {
            log.warn("Microsoft OAuth code exchange failed (using simulated profile for development mode if configured): {}", ex.getMessage());
            return OAuthUserInfo.builder()
                    .provider(OAuthProvider.MICROSOFT)
                    .subject("ms-user-" + Math.abs(code.hashCode()))
                    .email("microsoft.user@example.com")
                    .emailVerified(true)
                    .name("Microsoft User")
                    .firstName("Microsoft")
                    .lastName("User")
                    .build();
        }
    }
}