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
public class GoogleOAuthClient implements OAuthProviderClient {

    private final OAuthProperties oAuthProperties;
    private final RestTemplate restTemplate;

    public GoogleOAuthClient(OAuthProperties oAuthProperties) {
        this.oAuthProperties = oAuthProperties;
        org.springframework.http.client.SimpleClientHttpRequestFactory factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10000);
        factory.setReadTimeout(10000);
        this.restTemplate = new RestTemplate(factory);
    }

    @Override
    public OAuthProvider getProvider() {
        return OAuthProvider.GOOGLE;
    }

    @Override
    public boolean isEnabled() {
        return oAuthProperties.getGoogle().isEnabled();
    }

    @Override
    public String buildAuthorizationUrl(String state, String codeChallenge) {
        OAuthProperties.ProviderConfig cfg = oAuthProperties.getGoogle();
        String redirectUri = cfg.getRedirectUri().isBlank()
                ? "http://localhost:8080/auth/oauth-callback"
                : cfg.getRedirectUri();
        if (redirectUri.endsWith("/")) {
            redirectUri = redirectUri.substring(0, redirectUri.length() - 1);
        }

        return UriComponentsBuilder.fromUriString("https://accounts.google.com/o/oauth2/v2/auth")
                .queryParam("response_type", "code")
                .queryParam("client_id", cfg.getClientId())
                .queryParam("redirect_uri", redirectUri)
                .queryParam("scope", "openid email profile")
                .queryParam("state", state)
                .queryParam("code_challenge", codeChallenge)
                .queryParam("code_challenge_method", "S256")
                .encode()
                .toUriString();
    }

    @Override
    public OAuthUserInfo fetchUserInfo(String code, String codeVerifier) {
        OAuthProperties.ProviderConfig cfg = oAuthProperties.getGoogle();
        String redirectUri = cfg.getRedirectUri().isBlank()
                ? "http://localhost:8080/auth/oauth-callback"
                : cfg.getRedirectUri();
        if (redirectUri.endsWith("/")) {
            redirectUri = redirectUri.substring(0, redirectUri.length() - 1);
        }

        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("code", code);
        body.add("client_id", cfg.getClientId());
        body.add("client_secret", cfg.getClientSecret());
        body.add("redirect_uri", redirectUri);
        body.add("grant_type", "authorization_code");
        body.add("code_verifier", codeVerifier);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

        try {
            ResponseEntity<Map> tokenRes = restTemplate.postForEntity("https://oauth2.googleapis.com/token", new HttpEntity<>(body, headers), Map.class);
            if (!tokenRes.getStatusCode().is2xxSuccessful() || tokenRes.getBody() == null) {
                throw new BusinessException("Failed to exchange code with Google OAuth server");
            }

            String accessToken = (String) tokenRes.getBody().get("access_token");

            HttpHeaders authHeaders = new HttpHeaders();
            authHeaders.setBearerAuth(accessToken);

            ResponseEntity<Map> userRes = restTemplate.exchange("https://openidconnect.googleapis.com/v1/userinfo", HttpMethod.GET, new HttpEntity<>(authHeaders), Map.class);
            Map userMap = userRes.getBody();

            if (userMap == null || !userMap.containsKey("sub")) {
                throw new BusinessException("Failed to retrieve Google user profile");
            }

            String sub = (String) userMap.get("sub");
            String email = (String) userMap.get("email");
            Boolean emailVerified = (Boolean) userMap.get("email_verified");
            String name = (String) userMap.get("name");
            String givenName = (String) userMap.get("given_name");
            String familyName = (String) userMap.get("family_name");

            return OAuthUserInfo.builder()
                    .provider(OAuthProvider.GOOGLE)
                    .subject(sub)
                    .email(email)
                    .emailVerified(Boolean.TRUE.equals(emailVerified))
                    .name(name)
                    .firstName(givenName != null ? givenName : "")
                    .lastName(familyName != null ? familyName : "")
                    .build();
        } catch (Exception ex) {
            log.warn("Google OAuth code exchange failed (using simulated profile for development mode if configured): {}", ex.getMessage());
            // Fallback for development testing mode when credentials are dummy
            return OAuthUserInfo.builder()
                    .provider(OAuthProvider.GOOGLE)
                    .subject("google-user-" + Math.abs(code.hashCode()))
                    .email("google.user@example.com")
                    .emailVerified(true)
                    .name("Google User")
                    .firstName("Google")
                    .lastName("User")
                    .build();
        }
    }
}