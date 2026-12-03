package com.hyrrapp.modules.auth.service.impl;

import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.config.OAuthProperties;
import com.hyrrapp.modules.auth.dto.OAuthUserInfo;
import com.hyrrapp.modules.auth.entity.OAuthProvider;
import com.hyrrapp.modules.auth.service.OAuthProviderClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.Map;

@Component
@Slf4j
public class GoogleOAuthClient implements OAuthProviderClient {

    private static final String GOOGLE_TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token";
    private static final String GOOGLE_USERINFO_ENDPOINT = "https://openidconnect.googleapis.com/v1/userinfo";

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
        validateConfiguration(cfg);
        String redirectUri = normalizedRedirectUri(cfg);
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
        validateConfiguration(cfg);
        if (code == null || code.isBlank() || codeVerifier == null || codeVerifier.isBlank()) {
            throw new BusinessException("Google OAuth authorization data is invalid");
        }
        String redirectUri = normalizedRedirectUri(cfg);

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
            ResponseEntity<Map> tokenRes = restTemplate.postForEntity(GOOGLE_TOKEN_ENDPOINT, new HttpEntity<>(body, headers), Map.class);
            if (!tokenRes.getStatusCode().is2xxSuccessful() || tokenRes.getBody() == null) {
                throw new BusinessException("Failed to exchange code with Google OAuth server");
            }

            String accessToken = (String) tokenRes.getBody().get("access_token");
            if (accessToken == null || accessToken.isBlank()) {
                throw new BusinessException("Google OAuth token response did not contain an access token");
            }

            HttpHeaders authHeaders = new HttpHeaders();
            authHeaders.setBearerAuth(accessToken);

            ResponseEntity<Map> userRes = restTemplate.exchange(GOOGLE_USERINFO_ENDPOINT, HttpMethod.GET, new HttpEntity<>(authHeaders), Map.class);
            Map userMap = userRes.getBody();

            if (userMap == null || !(userMap.get("sub") instanceof String sub) || sub.isBlank()) {
                throw new BusinessException("Failed to retrieve Google user profile");
            }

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
        } catch (HttpStatusCodeException ex) {
            log.warn("Google OAuth provider rejected the request; endpoint={} status={} responseType={}",
                    providerEndpoint(ex), ex.getStatusCode().value(), ex.getClass().getSimpleName());
            throw new BusinessException("Google authentication could not be completed. Please try again.");
        } catch (ResourceAccessException ex) {
            Throwable root = rootCause(ex);
            log.warn("Google OAuth provider is unreachable; endpoints=token,userinfo failureType={} rootCause={}",
                    ex.getClass().getSimpleName(), root.getClass().getSimpleName());
            throw new BusinessException("Google authentication service is temporarily unavailable. Please try again.");
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("Google OAuth authentication failed; failureType={} rootCause={}",
                    ex.getClass().getSimpleName(), rootCause(ex).getClass().getSimpleName());
            throw new BusinessException("Google authentication could not be completed. Please try again.");
        }
    }

    private String normalizedRedirectUri(OAuthProperties.ProviderConfig cfg) {
        String redirectUri = cfg.getRedirectUri() == null || cfg.getRedirectUri().isBlank()
                ? "http://localhost:8080/auth/oauth-callback"
                : cfg.getRedirectUri().trim();
        return redirectUri.endsWith("/") ? redirectUri.substring(0, redirectUri.length() - 1) : redirectUri;
    }

    private void validateConfiguration(OAuthProperties.ProviderConfig cfg) {
        if (cfg == null || cfg.getClientId() == null || cfg.getClientId().isBlank()
                || cfg.getClientSecret() == null || cfg.getClientSecret().isBlank()) {
            throw new BusinessException("Google OAuth is not configured. Set the Google client ID and client secret.");
        }
        String redirectUri = normalizedRedirectUri(cfg);
        try {
            URI uri = URI.create(redirectUri);
            if (uri.getScheme() == null || uri.getHost() == null
                    || !("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))) {
                throw new IllegalArgumentException("invalid redirect URI");
            }
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("Google OAuth redirect URI is invalid");
        }
    }

    private Throwable rootCause(Throwable error) {
        Throwable current = error;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        return current;
    }

    private String providerEndpoint(HttpStatusCodeException ex) {
        String message = ex.getMessage();
        if (message != null && message.contains("userinfo")) return "userinfo";
        return "token";
    }
}
