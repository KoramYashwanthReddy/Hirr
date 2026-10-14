package com.hyrrapp.modules.integration.oauth.client;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.integration.exception.IntegrationException;
import com.hyrrapp.modules.integration.adapter.http.AdapterHttpClient;
import com.hyrrapp.modules.integration.oauth.config.OAuthProviderConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Enterprise HTTP Client for OAuth 2.0 Token Exchange, Token Refresh, and Remote Revocation.
 * Leverages AdapterHttpClient for SSRF protection, header redaction, and bounded timeouts.
 */
@Slf4j
@Component
public class OAuthTokenExchangeClient {

    private final AdapterHttpClient adapterHttpClient;
    private final ObjectMapper objectMapper;

    public OAuthTokenExchangeClient(AdapterHttpClient adapterHttpClient, ObjectMapper objectMapper) {
        this.adapterHttpClient = adapterHttpClient;
        this.objectMapper = objectMapper;
    }

    /**
     * Exchanges an authorization code for access and refresh tokens.
     */
    public Map<String, Object> exchangeAuthorizationCode(OAuthProviderConfig config,
                                                          String code,
                                                          String redirectUri,
                                                          String codeVerifier) {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("grant_type", "authorization_code");
        params.put("code", code);
        params.put("redirect_uri", redirectUri);

        if (codeVerifier != null && !codeVerifier.isBlank()) {
            params.put("code_verifier", codeVerifier);
        }

        return executeTokenRequest(config, params, "authorization_code");
    }

    /**
     * Exchanges a refresh token for an updated access token (and rotated refresh token if provided).
     */
    public Map<String, Object> refreshAccessToken(OAuthProviderConfig config, String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new BadRequestException("Refresh token is missing or empty");
        }

        Map<String, String> params = new LinkedHashMap<>();
        params.put("grant_type", "refresh_token");
        params.put("refresh_token", refreshToken);

        return executeTokenRequest(config, params, "refresh_token");
    }

    /**
     * Revokes a token with the remote OAuth provider if a revocation endpoint is supported.
     */
    public boolean revokeToken(OAuthProviderConfig config, String token) {
        if (config.getRevocationEndpoint() == null || config.getRevocationEndpoint().isBlank()) {
            return false;
        }

        try {
            Map<String, String> params = new LinkedHashMap<>();
            params.put("token", token);
            if (config.getClientId() != null) {
                params.put("client_id", config.getClientId());
            }
            if (config.getClientSecret() != null) {
                params.put("client_secret", config.getClientSecret());
            }

            String formBody = buildFormData(params);
            URI uri = URI.create(config.getRevocationEndpoint());

            HttpRequest.Builder reqBuilder = HttpRequest.newBuilder()
                    .uri(uri)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(formBody));

            HttpResponse<String> response = adapterHttpClient.execute(
                    reqBuilder,
                    uri,
                    config.getAllowedDomains(),
                    config.getProviderId(),
                    "oauth-revoke-" + UUID.randomUUID()
            );

            return response.statusCode() >= 200 && response.statusCode() < 300;
        } catch (Exception e) {
            log.warn("Remote token revocation request failed for provider {}: {}", config.getProviderId(), e.getMessage());
            return false;
        }
    }

    /**
     * Retrieves account profile details from provider's userInfoEndpoint using the access token.
     */
    public Map<String, Object> fetchUserInfo(OAuthProviderConfig config, String accessToken) {
        if (config.getUserInfoEndpoint() == null || config.getUserInfoEndpoint().isBlank()) {
            return Collections.emptyMap();
        }

        try {
            URI uri = URI.create(config.getUserInfoEndpoint());
            HttpRequest.Builder reqBuilder = HttpRequest.newBuilder()
                    .uri(uri)
                    .header("Authorization", "Bearer " + accessToken)
                    .header("Accept", "application/json")
                    .GET();

            HttpResponse<String> response = adapterHttpClient.execute(
                    reqBuilder,
                    uri,
                    config.getAllowedDomains(),
                    config.getProviderId(),
                    "oauth-userinfo-" + UUID.randomUUID()
            );

            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                return objectMapper.readValue(response.body(), new TypeReference<>() {});
            }
            log.warn("User info fetch returned status {} for provider {}", response.statusCode(), config.getProviderId());
            return Collections.emptyMap();
        } catch (Exception e) {
            log.warn("Failed to fetch user info for provider {}: {}", config.getProviderId(), e.getMessage());
            return Collections.emptyMap();
        }
    }

    /**
     * Parses an OIDC JWT ID token payload (without external network key retrieval) for basic identity assertions.
     */
    public Map<String, Object> parseOidcIdTokenPayload(String idToken) {
        if (idToken == null || !idToken.contains(".")) {
            return Collections.emptyMap();
        }
        try {
            String[] parts = idToken.split("\\.");
            if (parts.length < 2) return Collections.emptyMap();
            byte[] decoded = Base64.getUrlDecoder().decode(parts[1]);
            return objectMapper.readValue(decoded, new TypeReference<>() {});
        } catch (Exception e) {
            log.warn("Failed to parse OIDC ID token payload: {}", e.getMessage());
            return Collections.emptyMap();
        }
    }

    private Map<String, Object> executeTokenRequest(OAuthProviderConfig config, Map<String, String> formParams, String grantType) {
        try {
            URI uri = URI.create(config.getTokenEndpoint());
            HttpRequest.Builder reqBuilder = HttpRequest.newBuilder().uri(uri);

            if (config.isUseBasicAuthForTokenExchange() && config.getClientId() != null && config.getClientSecret() != null) {
                String auth = config.getClientId() + ":" + config.getClientSecret();
                String encodedAuth = Base64.getEncoder().encodeToString(auth.getBytes(StandardCharsets.UTF_8));
                reqBuilder.header("Authorization", "Basic " + encodedAuth);
            } else {
                if (config.getClientId() != null) {
                    formParams.put("client_id", config.getClientId());
                }
                if (config.getClientSecret() != null) {
                    formParams.put("client_secret", config.getClientSecret());
                }
            }

            String formBody = buildFormData(formParams);
            reqBuilder.header("Content-Type", "application/x-www-form-urlencoded")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(formBody));

            HttpResponse<String> response = adapterHttpClient.execute(
                    reqBuilder,
                    uri,
                    config.getAllowedDomains(),
                    config.getProviderId(),
                    "oauth-token-" + grantType + "-" + UUID.randomUUID()
            );

            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                Map<String, Object> body = objectMapper.readValue(response.body(), new TypeReference<>() {});
                if (body.containsKey("error")) {
                    String err = String.valueOf(body.get("error"));
                    String desc = body.containsKey("error_description") ? String.valueOf(body.get("error_description")) : err;
                    throw new IntegrationException("OAuth token endpoint returned error: " + desc, "OAUTH_TOKEN_ERROR");
                }
                return body;
            }

            // Error response handling
            log.error("OAuth token exchange failed with HTTP {} for provider {}", response.statusCode(), config.getProviderId());
            throw new IntegrationException("Failed to exchange OAuth token with provider (HTTP " + response.statusCode() + ")", "OAUTH_TOKEN_EXCHANGE_FAILED");
        } catch (IntegrationException e) {
            throw e;
        } catch (Exception e) {
            log.error("Exception during OAuth token request for provider {}: {}", config.getProviderId(), e.getMessage());
            throw new IntegrationException("OAuth token request failed: " + e.getMessage(), "OAUTH_NETWORK_ERROR");
        }
    }

    private String buildFormData(Map<String, String> data) {
        StringBuilder builder = new StringBuilder();
        for (Map.Entry<String, String> entry : data.entrySet()) {
            if (entry.getValue() == null) continue;
            if (!builder.isEmpty()) {
                builder.append("&");
            }
            builder.append(URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8));
            builder.append("=");
            builder.append(URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8));
        }
        return builder.toString();
    }
}
