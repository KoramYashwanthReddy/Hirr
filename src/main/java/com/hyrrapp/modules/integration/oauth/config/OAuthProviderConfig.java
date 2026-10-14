package com.hyrrapp.modules.integration.oauth.config;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Server-side trusted OAuth 2.0 configuration for an external integration provider.
 * Confidential client secrets are kept exclusively on the server and never exposed in client DTOs.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OAuthProviderConfig {

    private String providerId;
    private String name;
    private String authorizationEndpoint;
    private String tokenEndpoint;
    private String userInfoEndpoint;
    private String revocationEndpoint;
    private String clientId;
    private String clientSecret;

    @Builder.Default
    private List<String> defaultScopes = new ArrayList<>();

    @Builder.Default
    private List<String> requiredScopes = new ArrayList<>();

    @Builder.Default
    private boolean supportsPkce = true;

    @Builder.Default
    private boolean supportsOidc = false;

    @Builder.Default
    private List<String> allowedDomains = new ArrayList<>();

    @Builder.Default
    private boolean active = true;

    @Builder.Default
    private boolean useBasicAuthForTokenExchange = false;
}
