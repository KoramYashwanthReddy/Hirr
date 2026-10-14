package com.hyrrapp.modules.integration.oauth.config;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side trusted registry for external OAuth 2.0 provider configurations.
 * Prevents arbitrary user-controlled endpoints or malicious open-redirect URLs.
 */
@Slf4j
@Component
public class OAuthProviderConfigRegistry {

    private final Environment environment;
    private final Map<String, OAuthProviderConfig> providerConfigs = new ConcurrentHashMap<>();

    // Server-controlled allowed redirect prefixes
    private static final List<String> ALLOWED_REDIRECT_PATH_PATTERNS = List.of(
            "/api/v1/integrations/oauth/callback",
            "/app/integrations/callback.html",
            "/app/integrations/index.html"
    );

    public OAuthProviderConfigRegistry(Environment environment) {
        this.environment = environment;
    }

    @PostConstruct
    public void init() {
        registerBuiltInProviders();
    }

    private void registerBuiltInProviders() {
        // 1. GitHub Code & Developer Sync
        registerProvider(OAuthProviderConfig.builder()
                .providerId("github")
                .name("GitHub Developer Sync")
                .authorizationEndpoint("https://github.com/login/oauth/authorize")
                .tokenEndpoint("https://github.com/login/oauth/access_token")
                .userInfoEndpoint("https://api.github.com/user")
                .clientId(getEnvProperty("hyrrapp.integration.oauth.github.client-id", "mock-github-client-id"))
                .clientSecret(getEnvProperty("hyrrapp.integration.oauth.github.client-secret", "mock-github-client-secret"))
                .defaultScopes(List.of("read:user", "user:email", "repo"))
                .requiredScopes(List.of("read:user"))
                .supportsPkce(true)
                .supportsOidc(false)
                .allowedDomains(List.of("github.com", "api.github.com"))
                .useBasicAuthForTokenExchange(false)
                .build());

        // Greenhouse Harvest v3: OAuth authorization-code flow for partner integrations.
        registerProvider(OAuthProviderConfig.builder()
                .providerId("greenhouse-ats")
                .name("Greenhouse Harvest v3")
                .authorizationEndpoint("https://auth.greenhouse.io/authorize")
                .tokenEndpoint("https://auth.greenhouse.io/token")
                .clientId(getEnvProperty("hyrrapp.integration.oauth.greenhouse-ats.client-id", ""))
                .clientSecret(getEnvProperty("hyrrapp.integration.oauth.greenhouse-ats.client-secret", ""))
                .defaultScopes(List.of("harvest:candidates:list", "harvest:job_posts:list", "harvest:applications:list"))
                .requiredScopes(List.of("harvest:candidates:list"))
                .supportsPkce(false)
                .supportsOidc(false)
                .allowedDomains(List.of("auth.greenhouse.io", "harvest.greenhouse.io"))
                .useBasicAuthForTokenExchange(true)
                .build());

        // 2. Slack Workspace Notifications
        registerProvider(OAuthProviderConfig.builder()
                .providerId("slack")
                .name("Slack Workspace Notifications")
                .authorizationEndpoint("https://slack.com/oauth/v2/authorize")
                .tokenEndpoint("https://slack.com/api/oauth.v2.access")
                .userInfoEndpoint("https://slack.com/api/auth.test")
                .revocationEndpoint("https://slack.com/api/auth.revoke")
                .clientId(getEnvProperty("hyrrapp.integration.oauth.slack.client-id", ""))
                .clientSecret(getEnvProperty("hyrrapp.integration.oauth.slack.client-secret", ""))
                .defaultScopes(List.of("chat:write", "channels:read", "groups:read"))
                .requiredScopes(List.of("chat:write"))
                .supportsPkce(false)
                .supportsOidc(false)
                .allowedDomains(List.of("slack.com", "api.slack.com"))
                .useBasicAuthForTokenExchange(true)
                .build());

        // 3. Microsoft Teams Collaboration
        registerProvider(OAuthProviderConfig.builder()
                .providerId("microsoft-teams")
                .name("Microsoft Teams Collaboration")
                .authorizationEndpoint("https://login.microsoftonline.com/common/oauth2/v2.0/authorize")
                .tokenEndpoint("https://login.microsoftonline.com/common/oauth2/v2.0/token")
                .userInfoEndpoint("https://graph.microsoft.com/v1.0/me")
                .clientId(getEnvProperty("hyrrapp.integration.oauth.microsoft-teams.client-id", "mock-ms-client-id"))
                .clientSecret(getEnvProperty("hyrrapp.integration.oauth.microsoft-teams.client-secret", "mock-ms-client-secret"))
                .defaultScopes(List.of("openid", "profile", "email", "offline_access", "Team.ReadBasic.All"))
                .requiredScopes(List.of("openid", "offline_access"))
                .supportsPkce(true)
                .supportsOidc(true)
                .allowedDomains(List.of("login.microsoftonline.com", "graph.microsoft.com"))
                .useBasicAuthForTokenExchange(false)
                .build());

        // 4. Zoom Video Conferencing
        registerProvider(OAuthProviderConfig.builder()
                .providerId("zoom-meetings")
                .name("Zoom Video Conferencing")
                .authorizationEndpoint("https://zoom.us/oauth/authorize")
                .tokenEndpoint("https://zoom.us/oauth/token")
                .userInfoEndpoint("https://api.zoom.us/v2/users/me")
                .revocationEndpoint("https://zoom.us/oauth/revoke")
                .clientId(getEnvProperty("hyrrapp.integration.oauth.zoom-meetings.client-id", "mock-zoom-client-id"))
                .clientSecret(getEnvProperty("hyrrapp.integration.oauth.zoom-meetings.client-secret", "mock-zoom-client-secret"))
                .defaultScopes(List.of("meeting:read", "meeting:write", "offline_access"))
                .requiredScopes(List.of("meeting:read"))
                .supportsPkce(true)
                .supportsOidc(false)
                .allowedDomains(List.of("zoom.us", "api.zoom.us"))
                .useBasicAuthForTokenExchange(true)
                .build());

        // 5. Lever Candidate Sync
        registerProvider(OAuthProviderConfig.builder()
                .providerId("lever-ats")
                .name("Lever Candidate Sync")
                .authorizationEndpoint("https://auth.lever.co/authorize")
                .tokenEndpoint("https://auth.lever.co/oauth/token")
                .clientId(getEnvProperty("hyrrapp.integration.oauth.lever-ats.client-id", "mock-lever-client-id"))
                .clientSecret(getEnvProperty("hyrrapp.integration.oauth.lever-ats.client-secret", "mock-lever-client-secret"))
                .defaultScopes(List.of("opportunities:read", "offline_access"))
                .requiredScopes(List.of("opportunities:read"))
                .supportsPkce(true)
                .supportsOidc(false)
                .allowedDomains(List.of("auth.lever.co", "api.lever.co"))
                .useBasicAuthForTokenExchange(true)
                .build());

        log.info("OAuthProviderConfigRegistry initialized with {} providers", providerConfigs.size());
    }

    public void registerProvider(OAuthProviderConfig config) {
        if (config != null && config.getProviderId() != null) {
            providerConfigs.put(config.getProviderId().toLowerCase().trim(), config);
        }
    }

    public Optional<OAuthProviderConfig> getProviderConfig(String providerId) {
        if (providerId == null) return Optional.empty();
        return Optional.ofNullable(providerConfigs.get(providerId.toLowerCase().trim()));
    }

    public OAuthProviderConfig getRequiredProviderConfig(String providerId) {
        return getProviderConfig(providerId)
                .orElseThrow(() -> new IllegalArgumentException("OAuth configuration not found for provider: " + providerId));
    }

    public boolean supportsProvider(String providerId) {
        if (providerId == null) return false;
        OAuthProviderConfig config = providerConfigs.get(providerId.toLowerCase().trim());
        return config != null && config.isActive();
    }

    /**
     * Validates that a requested redirect URI conforms to server-approved patterns, preventing open redirect attacks.
     */
    public boolean isValidRedirectUri(String redirectUri) {
        if (redirectUri == null || redirectUri.isBlank()) {
            return false;
        }
        try {
            URI uri = URI.create(redirectUri);
            String path = uri.getPath();
            if (path == null) return false;

            for (String allowedPattern : ALLOWED_REDIRECT_PATH_PATTERNS) {
                if (path.endsWith(allowedPattern) || path.equals(allowedPattern)) {
                    return true;
                }
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    private String getEnvProperty(String key, String fallback) {
        String val = environment.getProperty(key);
        return (val != null && !val.isBlank()) ? val : fallback;
    }
}
