package com.hyrrapp.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SupportWebhookConfigurationSafetyTest {

    private static final String JWT_SECRET =
            "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970337336763979244226452948404D6351";
    private static final String WEBHOOK_SECRET =
            "production-support-webhook-signing-material-minimum-32-bytes";

    @Test
    void productionRejectsMissingSupportWebhookSecret() {
        MockEnvironment environment = productionEnvironment();

        assertThatThrownBy(() -> new ConfigurationSafetyValidator(environment).validateConfigurationSafety())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Missing mandatory support webhook signing key");
    }

    @Test
    void productionRejectsMissingServiceJwtSecret() {
        MockEnvironment environment = productionEnvironment();
        environment.setProperty("hyrrapp.support.omnichannel.webhook-signing-key", WEBHOOK_SECRET);
        environment.setProperty("hyrrapp.jwt.service-secret", "");

        assertThatThrownBy(() -> new ConfigurationSafetyValidator(environment).validateConfigurationSafety())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Missing mandatory service JWT signing key");
    }

    @Test
    void productionRejectsSharedUserAndServiceJwtKeys() {
        MockEnvironment environment = productionEnvironment();
        environment.setProperty("hyrrapp.jwt.service-secret", JWT_SECRET);

        assertThatThrownBy(() -> new ConfigurationSafetyValidator(environment).validateConfigurationSafety())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("User and service JWT signing keys must be distinct");
    }

    @Test
    void productionRejectsWeakSupportWebhookSecret() {
        MockEnvironment environment = productionEnvironment();
        environment.setProperty("hyrrapp.support.omnichannel.webhook-signing-key", "short-key");

        assertThatThrownBy(() -> new ConfigurationSafetyValidator(environment).validateConfigurationSafety())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("at least 256 bits (32 bytes)");
    }

    @Test
    void productionAcceptsStrongWebhookSecretAndContinuesValidatingOtherSettings() {
        MockEnvironment environment = productionEnvironment();
        environment.setProperty("hyrrapp.support.omnichannel.webhook-signing-key", WEBHOOK_SECRET);

        assertThatThrownBy(() -> new ConfigurationSafetyValidator(environment).validateConfigurationSafety())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("app.redis.enabled")
                .hasMessageNotContaining("webhook-signing-key");
    }

    private MockEnvironment productionEnvironment() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("prod");
        environment.setProperty("hyrrapp.jwt.secret", JWT_SECRET);
        environment.setProperty("hyrrapp.security.encryption.master-key",
                "billing-encryption-material-2026-a1b2c3d4e5f6");
        environment.setProperty("hyrrapp.jwt.service-secret",
                "production-service-jwt-signing-material-minimum-32-bytes");
        environment.setProperty("spring.datasource.url", "jdbc:postgresql://db.internal:5432/hyrrapp_prod?sslmode=verify-full");
        environment.setProperty("spring.datasource.username", "hyrrapp_app");
        environment.setProperty("spring.datasource.password", "strong_production_pass_98765");
        environment.setProperty("spring.flyway.user", "hyrrapp_migrator");
        environment.setProperty("spring.flyway.password", "strong_flyway_pass_98765");
        environment.setProperty("app.redis.enabled", "false");
        return environment;
    }
}
