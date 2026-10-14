package com.hyrrapp.modules.integration.oauth;

import com.hyrrapp.modules.integration.oauth.config.OAuthProviderConfig;
import com.hyrrapp.modules.integration.oauth.config.OAuthProviderConfigRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OAuthProviderConfigRegistryTest {

    private OAuthProviderConfigRegistry registry;

    @BeforeEach
    void setUp() {
        MockEnvironment env = new MockEnvironment();
        registry = new OAuthProviderConfigRegistry(env);
        registry.init();
    }

    @Test
    @DisplayName("Registry should initialize all supported integration providers")
    void testSupportedProvidersInitialized() {
        assertThat(registry.supportsProvider("github")).isTrue();
        assertThat(registry.supportsProvider("slack")).isTrue();
        assertThat(registry.supportsProvider("microsoft-teams")).isTrue();
        assertThat(registry.supportsProvider("zoom-meetings")).isTrue();
        assertThat(registry.supportsProvider("lever-ats")).isTrue();
        assertThat(registry.supportsProvider("unknown-provider")).isFalse();
    }

    @Test
    @DisplayName("Provider configuration should enforce PKCE and OIDC capabilities accurately")
    void testProviderCapabilities() {
        OAuthProviderConfig github = registry.getRequiredProviderConfig("github");
        assertThat(github.isSupportsPkce()).isTrue();
        assertThat(github.isSupportsOidc()).isFalse();
        assertThat(github.getAllowedDomains()).contains("github.com");

        OAuthProviderConfig ms = registry.getRequiredProviderConfig("microsoft-teams");
        assertThat(ms.isSupportsPkce()).isTrue();
        assertThat(ms.isSupportsOidc()).isTrue();
        assertThat(ms.getAllowedDomains()).contains("login.microsoftonline.com");

        OAuthProviderConfig slack = registry.getRequiredProviderConfig("slack");
        assertThat(slack.getRevocationEndpoint()).isNotBlank();
        assertThat(slack.isUseBasicAuthForTokenExchange()).isTrue();
    }

    @Test
    @DisplayName("isValidRedirectUri should validate allowed callback paths and prevent open redirects")
    void testRedirectUriValidation() {
        assertThat(registry.isValidRedirectUri("https://app.hyrrapp.com/api/v1/integrations/oauth/callback")).isTrue();
        assertThat(registry.isValidRedirectUri("/api/v1/integrations/oauth/callback")).isTrue();
        assertThat(registry.isValidRedirectUri("https://app.hyrrapp.com/app/integrations/index.html")).isTrue();

        // Malicious open redirect targets must be rejected
        assertThat(registry.isValidRedirectUri("https://evil-attacker.com/steal-code")).isFalse();
        assertThat(registry.isValidRedirectUri("javascript:alert(1)")).isFalse();
        assertThat(registry.isValidRedirectUri("")).isFalse();
        assertThat(registry.isValidRedirectUri(null)).isFalse();
    }

    @Test
    @DisplayName("getRequiredProviderConfig should throw for unknown provider")
    void testUnknownProviderThrows() {
        assertThatThrownBy(() -> registry.getRequiredProviderConfig("non-existent"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
