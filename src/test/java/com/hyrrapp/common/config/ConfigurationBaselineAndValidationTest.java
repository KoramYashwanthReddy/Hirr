package com.hyrrapp.common.config;

import com.hyrrapp.config.ConfigurationSafetyValidator;
import com.hyrrapp.config.HyrrappSecurityProperties;
import com.hyrrapp.config.JwtProperties;
import com.hyrrapp.config.StorageProperties;
import com.hyrrapp.config.WebhookProperties;
import com.hyrrapp.config.redis.RedisProperties;
import com.hyrrapp.modules.automation.config.AutomationProperties;
import com.hyrrapp.modules.email.config.EmailProperties;
import com.hyrrapp.modules.websocket.config.WebSocketProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Module 07 Specification Test: Centralized Configuration Management, Typed Property Binding,
 * Environment Isolation, and Production Safety Validation.
 */
@SpringBootTest
@ActiveProfiles("test")
@DisplayName("Module 07: Centralized Configuration Management and Safety Test")
public class ConfigurationBaselineAndValidationTest {

    private static void configureProductionDependencies(MockEnvironment environment) {
        environment.setProperty("hyrrapp.security.encryption.master-key", "billing-encryption-material-2026-a1b2c3d4e5f6");
        environment.setProperty("hyrrapp.support.omnichannel.webhook-signing-key", "support-webhook-signing-material-2026-a1b2c3");
        environment.setProperty("hyrrapp.payment.razorpay.key-id", "rzp_live_config_validation_key");
        environment.setProperty("hyrrapp.payment.razorpay.key-secret", "razorpay-config-validation-secret-2026");
        environment.setProperty("hyrrapp.payment.razorpay.webhook-secret", "razorpay-webhook-validation-secret-2026");
        environment.setProperty("hyrrapp.auth.password-reset-url", "https://hirrapp.com/auth/reset-password");
        environment.setProperty("spring.datasource.username", "hyrrapp_app");
        environment.setProperty("spring.flyway.user", "hyrrapp_migrator");
        environment.setProperty("spring.flyway.password", "vault_flyway_migrator_pass_98765");
        environment.setProperty("spring.data.redis.ssl.enabled", "true");
    }

    @Autowired
    private Environment environment;

    @Autowired
    private JwtProperties jwtProperties;

    @Autowired
    private HyrrappSecurityProperties securityProperties;

    @Autowired
    private WebhookProperties webhookProperties;

    @Autowired
    private StorageProperties storageProperties;

    @Autowired
    private RedisProperties redisProperties;

    @Autowired
    private EmailProperties emailProperties;

    @Autowired
    private AutomationProperties automationProperties;

    @Autowired
    private WebSocketProperties webSocketProperties;

    @Autowired
    private ConfigurationSafetyValidator safetyValidator;

    @Nested
    @DisplayName("1. Typed Configuration Property Binding")
    class TypedPropertyBindingTests {

        @Test
        @DisplayName("JwtProperties binds secret key and expiration period correctly")
        void testJwtPropertiesBinding() {
            assertThat(jwtProperties).isNotNull();
            assertThat(jwtProperties.getSecret()).isNotBlank();
            assertThat(jwtProperties.getSecret().getBytes().length).isGreaterThanOrEqualTo(32);
            assertThat(jwtProperties.getExpirationMs()).isPositive();
        }

        @Test
        @DisplayName("HyrrappSecurityProperties binds CORS origins and encryption structure")
        void testSecurityPropertiesBinding() {
            assertThat(securityProperties).isNotNull();
            assertThat(securityProperties.getCors()).isNotNull();
            assertThat(securityProperties.getCors().getAllowedOrigins()).isNotNull();
            assertThat(securityProperties.getEncryption()).isNotNull();
        }

        @Test
        @DisplayName("WebhookProperties binds delivery and recovery policies with safe defaults")
        void testWebhookPropertiesBinding() {
            assertThat(webhookProperties).isNotNull();
            assertThat(webhookProperties.isAllowHttp()).isFalse();
            assertThat(webhookProperties.getDelivery()).isNotNull();
            assertThat(webhookProperties.getDelivery().getMaxAttempts()).isGreaterThanOrEqualTo(1);
            assertThat(webhookProperties.getDelivery().getConnectTimeoutSeconds()).isGreaterThan(0);
            assertThat(webhookProperties.getDelivery().getRequestTimeoutSeconds()).isGreaterThan(0);
            assertThat(webhookProperties.getRecovery().getMaxManualReplays()).isGreaterThanOrEqualTo(1);
        }

        @Test
        @DisplayName("StorageProperties binds documents, branding, and invoice paths")
        void testStoragePropertiesBinding() {
            assertThat(storageProperties).isNotNull();
            assertThat(storageProperties.getDocuments()).isEqualTo("data/documents");
            assertThat(storageProperties.getBranding()).isEqualTo("data/company-branding");
            assertThat(storageProperties.getInvoices()).isEqualTo("data/invoices");
        }

        @Test
        @DisplayName("Existing modular properties bind correctly in the active environment")
        void testModularPropertiesBinding() {
            assertThat(redisProperties).isNotNull();
            assertThat(emailProperties).isNotNull();
            assertThat(automationProperties).isNotNull();
            assertThat(webSocketProperties).isNotNull();
            assertThat(webSocketProperties.getEndpoint()).isEqualTo("/ws");
        }
    }

    @Nested
    @DisplayName("2. Startup Configuration Safety and Production Invariants")
    class StartupSafetyValidationTests {

        @Test
        @DisplayName("Active test profile passes configuration safety checks")
        void testActiveEnvironmentSafety() {
            assertThatCode(() -> safetyValidator.validateConfigurationSafety())
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("Production environment rejects placeholder JWT secret from .env.example")
        void testProductionRejectsPlaceholderJwtSecret() {
            MockEnvironment mockEnv = new MockEnvironment();
            mockEnv.setActiveProfiles("prod");
            configureProductionDependencies(mockEnv);
            mockEnv.setProperty("hyrrapp.jwt.secret", "your_jwt_secret_min_64_hex_chars_here");
            mockEnv.setProperty("spring.datasource.url", "jdbc:postgresql://postgres:5432/hyrrapp?sslmode=verify-full");
            mockEnv.setProperty("spring.datasource.password", "strong_production_pass_98765");

            ConfigurationSafetyValidator validator = new ConfigurationSafetyValidator(mockEnv);

            assertThatThrownBy(validator::validateConfigurationSafety)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("placeholder or insecure credentials");
        }

        @Test
        @DisplayName("Production environment rejects short JWT secret (< 32 bytes)")
        void testProductionRejectsShortJwtSecret() {
            MockEnvironment mockEnv = new MockEnvironment();
            mockEnv.setActiveProfiles("prod");
            configureProductionDependencies(mockEnv);
            mockEnv.setProperty("hyrrapp.jwt.secret", "short-secret-12345");
            mockEnv.setProperty("spring.datasource.url", "jdbc:postgresql://postgres:5432/hyrrapp?sslmode=verify-full");
            mockEnv.setProperty("spring.datasource.password", "strong_production_pass_98765");

            ConfigurationSafetyValidator validator = new ConfigurationSafetyValidator(mockEnv);

            assertThatThrownBy(validator::validateConfigurationSafety)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("at least 256 bits (32 bytes)");
        }

        @Test
        @DisplayName("Production environment rejects missing JWT secret")
        void testProductionRejectsMissingJwtSecret() {
            MockEnvironment mockEnv = new MockEnvironment();
            mockEnv.setActiveProfiles("prod");
            configureProductionDependencies(mockEnv);
            mockEnv.setProperty("spring.datasource.url", "jdbc:postgresql://postgres:5432/hyrrapp?sslmode=verify-full");
            mockEnv.setProperty("spring.datasource.password", "strong_production_pass_98765");

            ConfigurationSafetyValidator validator = new ConfigurationSafetyValidator(mockEnv);

            assertThatThrownBy(validator::validateConfigurationSafety)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Missing mandatory JWT secret");
        }

        @Test
        @DisplayName("Production environment rejects in-memory H2 datasource URL")
        void testProductionRejectsH2Datasource() {
            MockEnvironment mockEnv = new MockEnvironment();
            mockEnv.setActiveProfiles("prod");
            configureProductionDependencies(mockEnv);
            mockEnv.setProperty("hyrrapp.jwt.secret", "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970337336763979244226452948404D6351");
            mockEnv.setProperty("hyrrapp.jwt.service-secret", "distinct-production-service-jwt-key-minimum-32-bytes");
            mockEnv.setProperty("spring.datasource.url", "jdbc:h2:mem:testdb");
            mockEnv.setProperty("spring.datasource.password", "strong_production_pass_98765");

            ConfigurationSafetyValidator validator = new ConfigurationSafetyValidator(mockEnv);

            assertThatThrownBy(validator::validateConfigurationSafety)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("In-memory H2 database is prohibited in production");
        }

        @Test
        @DisplayName("Production environment rejects placeholder database password")
        void testProductionRejectsPlaceholderDbPassword() {
            MockEnvironment mockEnv = new MockEnvironment();
            mockEnv.setActiveProfiles("prod");
            configureProductionDependencies(mockEnv);
            mockEnv.setProperty("hyrrapp.jwt.secret", "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970337336763979244226452948404D6351");
            mockEnv.setProperty("hyrrapp.jwt.service-secret", "distinct-production-service-jwt-key-minimum-32-bytes");
            mockEnv.setProperty("spring.datasource.url", "jdbc:postgresql://postgres:5432/hyrrapp?sslmode=verify-full");
            mockEnv.setProperty("spring.datasource.password", "your_database_password_here");

            ConfigurationSafetyValidator validator = new ConfigurationSafetyValidator(mockEnv);

            assertThatThrownBy(validator::validateConfigurationSafety)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Production database password cannot use placeholder credentials");
        }

        @Test
        @DisplayName("Production environment succeeds with valid production configuration")
        void testProductionAcceptsValidConfiguration() {
            MockEnvironment mockEnv = new MockEnvironment();
            mockEnv.setActiveProfiles("prod");
            configureProductionDependencies(mockEnv);
            mockEnv.setProperty("hyrrapp.jwt.secret", "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970337336763979244226452948404D6351");
            mockEnv.setProperty("hyrrapp.jwt.service-secret", "distinct-production-service-jwt-key-minimum-32-bytes");
            mockEnv.setProperty("spring.datasource.url", "jdbc:postgresql://db.internal:5432/hyrrapp_prod?sslmode=verify-full");
            mockEnv.setProperty("spring.datasource.password", "super_secure_vault_managed_pass_4981!");
            mockEnv.setProperty("app.redis.enabled", "true");
            mockEnv.setProperty("app.redis.host", "redis.internal");
            mockEnv.setProperty("spring.data.redis.password", "vault_managed_redis_password_4981!");
            mockEnv.setProperty("hyrrapp.redis.fallback-to-memory", "false");

            ConfigurationSafetyValidator validator = new ConfigurationSafetyValidator(mockEnv);

            assertThatCode(validator::validateConfigurationSafety).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("Production environment rejects in-memory Redis fallback")
        void testProductionRejectsRedisMemoryFallback() {
            MockEnvironment mockEnv = new MockEnvironment();
            mockEnv.setActiveProfiles("prod");
            configureProductionDependencies(mockEnv);
            mockEnv.setProperty("hyrrapp.jwt.secret", "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970337336763979244226452948404D6351");
            mockEnv.setProperty("hyrrapp.jwt.service-secret", "distinct-production-service-jwt-key-minimum-32-bytes");
            mockEnv.setProperty("spring.datasource.url", "jdbc:postgresql://db.internal:5432/hyrrapp_prod?sslmode=verify-full");
            mockEnv.setProperty("spring.datasource.password", "super_secure_vault_managed_pass_4981!");
            mockEnv.setProperty("app.redis.enabled", "true");
            mockEnv.setProperty("app.redis.host", "redis.internal");
            mockEnv.setProperty("spring.data.redis.password", "vault_managed_redis_password_4981!");
            mockEnv.setProperty("hyrrapp.redis.fallback-to-memory", "true");

            ConfigurationSafetyValidator validator = new ConfigurationSafetyValidator(mockEnv);

            assertThatThrownBy(validator::validateConfigurationSafety)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("In-memory Redis fallback is prohibited in production");
        }

        @Test
        @DisplayName("Production environment rejects a missing Redis password")
        void testProductionRejectsMissingRedisPassword() {
            MockEnvironment mockEnv = new MockEnvironment();
            mockEnv.setActiveProfiles("prod");
            configureProductionDependencies(mockEnv);
            mockEnv.setProperty("hyrrapp.jwt.secret", "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970337336763979244226452948404D6351");
            mockEnv.setProperty("hyrrapp.jwt.service-secret", "distinct-production-service-jwt-key-minimum-32-bytes");
            mockEnv.setProperty("spring.datasource.url", "jdbc:postgresql://db.internal:5432/hyrrapp_prod?sslmode=verify-full");
            mockEnv.setProperty("spring.datasource.password", "super_secure_vault_managed_pass_4981!");
            mockEnv.setProperty("app.redis.enabled", "true");
            mockEnv.setProperty("spring.data.redis.host", "redis.internal");
            mockEnv.setProperty("hyrrapp.redis.fallback-to-memory", "false");

            ConfigurationSafetyValidator validator = new ConfigurationSafetyValidator(mockEnv);

            assertThatThrownBy(validator::validateConfigurationSafety)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Redis requires a non-placeholder password");
        }

        @Test
        @DisplayName("Production environment rejects placeholder internal service key")
        void testProductionRejectsPlaceholderInternalServiceKey() {
            MockEnvironment mockEnv = new MockEnvironment();
            mockEnv.setActiveProfiles("prod");
            configureProductionDependencies(mockEnv);
            mockEnv.setProperty("hyrrapp.jwt.secret", "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970337336763979244226452948404D6351");
            mockEnv.setProperty("hyrrapp.jwt.service-secret", "distinct-production-service-jwt-key-minimum-32-bytes");
            mockEnv.setProperty("spring.datasource.url", "jdbc:postgresql://db.internal:5432/hyrrapp_prod?sslmode=verify-full");
            mockEnv.setProperty("spring.datasource.password", "super_secure_vault_managed_pass_4981!");
            mockEnv.setProperty("app.redis.enabled", "true");
            mockEnv.setProperty("app.redis.host", "redis.internal");
            mockEnv.setProperty("spring.data.redis.password", "redis-config-validation-secret-2026");
            mockEnv.setProperty("hyrrapp.services.internal-service-key", "internal-service-secret-key-min-32-chars-long");

            ConfigurationSafetyValidator validator = new ConfigurationSafetyValidator(mockEnv);

            assertThatThrownBy(validator::validateConfigurationSafety)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("placeholder or insecure credentials");
        }

        @Test
        @DisplayName("Production environment rejects short internal service key (< 32 chars)")
        void testProductionRejectsShortInternalServiceKey() {
            MockEnvironment mockEnv = new MockEnvironment();
            mockEnv.setActiveProfiles("prod");
            configureProductionDependencies(mockEnv);
            mockEnv.setProperty("hyrrapp.jwt.secret", "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970337336763979244226452948404D6351");
            mockEnv.setProperty("hyrrapp.jwt.service-secret", "distinct-production-service-jwt-key-minimum-32-bytes");
            mockEnv.setProperty("spring.datasource.url", "jdbc:postgresql://db.internal:5432/hyrrapp_prod?sslmode=verify-full");
            mockEnv.setProperty("spring.datasource.password", "super_secure_vault_managed_pass_4981!");
            mockEnv.setProperty("app.redis.enabled", "true");
            mockEnv.setProperty("app.redis.host", "redis.internal");
            mockEnv.setProperty("spring.data.redis.password", "redis-config-validation-secret-2026");
            mockEnv.setProperty("hyrrapp.services.internal-service-key", "short-internal-key-123");

            ConfigurationSafetyValidator validator = new ConfigurationSafetyValidator(mockEnv);

            assertThatThrownBy(validator::validateConfigurationSafety)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("at least 256 bits (32 bytes)");
        }
    }

    @Nested
    @DisplayName("3. Secret Masking and Diagnostic Protection")
    class SecretMaskingTests {

        @Test
        @DisplayName("maskSecret replaces credentials with safe protected token descriptor")
        void testMaskSecretReplacesCleartext() {
            String secretKey = "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970";
            String masked = ConfigurationSafetyValidator.maskSecret(secretKey);

            assertThat(masked).doesNotContain(secretKey);
            assertThat(masked).contains("[PROTECTED - 64 chars]");
        }

        @Test
        @DisplayName("maskSecret handles null and blank safely")
        void testMaskSecretHandlesEmpty() {
            assertThat(ConfigurationSafetyValidator.maskSecret(null)).isEqualTo("[EMPTY]");
            assertThat(ConfigurationSafetyValidator.maskSecret("")).isEqualTo("[EMPTY]");
            assertThat(ConfigurationSafetyValidator.maskSecret("   ")).isEqualTo("[EMPTY]");
        }

        @Test
        @DisplayName("Prohibited secret detection recognizes common insecure defaults")
        void testProhibitedSecretTaxonomy() {
            assertThat(ConfigurationSafetyValidator.isProhibitedSecret("secret")).isTrue();
            assertThat(ConfigurationSafetyValidator.isProhibitedSecret("password")).isTrue();
            assertThat(ConfigurationSafetyValidator.isProhibitedSecret("change-me")).isTrue();
            assertThat(ConfigurationSafetyValidator.isProhibitedSecret("your_jwt_secret_min_64_hex_chars_here")).isTrue();
            assertThat(ConfigurationSafetyValidator.isProhibitedSecret("your_database_password_here")).isTrue();
            assertThat(ConfigurationSafetyValidator.isProhibitedSecret("production_strong_secret_kjd9823hjdks823")).isFalse();
        }
    }

    @Nested
    @DisplayName("4. Environment and Profile Isolation")
    class EnvironmentIsolationTests {

        @Test
        @DisplayName("Test environment is not recognized as production")
        void testTestEnvironmentIsNotProduction() {
            assertThat(safetyValidator.isProductionEnvironment()).isFalse();
        }

        @Test
        @DisplayName("Prod and production profiles are accurately identified")
        void testProductionProfileIdentification() {
            MockEnvironment prodEnv = new MockEnvironment();
            prodEnv.setActiveProfiles("prod");
            assertThat(new ConfigurationSafetyValidator(prodEnv).isProductionEnvironment()).isTrue();

            MockEnvironment altProdEnv = new MockEnvironment();
            altProdEnv.setActiveProfiles("production");
            assertThat(new ConfigurationSafetyValidator(altProdEnv).isProductionEnvironment()).isTrue();

            MockEnvironment devEnv = new MockEnvironment();
            devEnv.setActiveProfiles("dev");
            assertThat(new ConfigurationSafetyValidator(devEnv).isProductionEnvironment()).isFalse();
        }
    }
}
