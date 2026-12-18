package com.hyrrapp.modules.billing.security;

import com.hyrrapp.common.observability.logging.SensitiveDataMaskingConverter;
import com.hyrrapp.common.observability.logging.SensitiveDataRedactor;
import com.hyrrapp.config.ConfigurationSafetyValidator;
import com.hyrrapp.config.DotenvEnvironmentPostProcessor;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.modules.billing.entity.BillingSettingEntity;
import com.hyrrapp.modules.billing.observability.health.BillingSubsystemHealthIndicator;
import com.hyrrapp.modules.billing.payment.RazorpayPaymentProviderAdapter;
import com.hyrrapp.modules.billing.security.protection.DataProtectionEncryptionServiceImpl;
import com.hyrrapp.modules.billing.repository.BillingSettingRepository;
import com.hyrrapp.modules.billing.service.RazorpayHelperService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.env.MockEnvironment;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Module 15 Test Suite: Enterprise Secrets Management, Deployment Configuration & Production Safety.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 15: Secrets Management, Deployment Configuration & Production Safety")
public class Module15SecretsAndDeploymentSafetyTest {

    // =========================================================================
    // 1. CONFIGURATION SAFETY VALIDATOR TESTS
    // =========================================================================
    @Nested
    @DisplayName("1. Production Configuration Safety Validator")
    class ProductionConfigurationSafetyTests {

        private MockEnvironment createValidProdEnv() {
            MockEnvironment env = new MockEnvironment();
            env.setActiveProfiles("prod");
            env.setProperty("hyrrapp.jwt.secret", "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970337336763979244226452948404D6351");
            env.setProperty("hyrrapp.jwt.service-secret", "distinct-production-service-jwt-key-minimum-32-bytes");
            env.setProperty("hyrrapp.security.encryption.master-key", "dedicated-vault-billing-encryption-key-minimum-32-bytes");
            env.setProperty("spring.datasource.url", "jdbc:postgresql://db.prod.internal:5432/hyrrapp_prod?sslmode=verify-full");
            env.setProperty("spring.datasource.username", "hyrrapp_app");
            env.setProperty("spring.datasource.password", "vault_db_pass_9281!xK#");
            env.setProperty("spring.flyway.user", "hyrrapp_migrator");
            env.setProperty("spring.flyway.password", "vault_flyway_migrator_pass_9281!xK#");
            env.setProperty("app.redis.enabled", "true");
            env.setProperty("app.redis.host", "redis.prod.internal");
            env.setProperty("spring.data.redis.ssl.enabled", "true");
            env.setProperty("spring.data.redis.password", "vault_managed_redis_password_9281!xK#");
            env.setProperty("hyrrapp.services.internal-service-key", "a_very_secure_internal_service_key_min_32_bytes_long!");
            env.setProperty("hyrrapp.payment.razorpay.key-id", "rzp_live_1234567890ABCDEF");
            env.setProperty("hyrrapp.payment.razorpay.key-secret", "real_razorpay_secret_key_8923hjkds");
            env.setProperty("hyrrapp.payment.razorpay.webhook-secret", "webhook_signing_secret_981273918273");
            env.setProperty("hyrrapp.security.cors.allowed-origins", "https://hyrrapp.com,https://app.hyrrapp.com");
            env.setProperty("management.endpoints.web.exposure.include", "health,info,metrics");
            env.setProperty("hyrrapp.support.omnichannel.webhook-signing-key", "production-support-webhook-signing-material-minimum-32-bytes");
            env.setProperty("hyrrapp.auth.password-reset-url", "https://app.hyrrapp.com/auth/reset-password");
            return env;
        }

        @Test
        @DisplayName("Valid production configuration succeeds without exception")
        void testValidProductionConfig_Succeeds() {
            MockEnvironment env = createValidProdEnv();
            ConfigurationSafetyValidator validator = new ConfigurationSafetyValidator(env);
            assertThatCode(validator::validateConfigurationSafety).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("Production profile rejects missing JWT secret")
        void testProductionRejectsMissingJwtSecret() {
            MockEnvironment env = createValidProdEnv();
            env.setProperty("hyrrapp.jwt.secret", "");

            ConfigurationSafetyValidator validator = new ConfigurationSafetyValidator(env);
            assertThatThrownBy(validator::validateConfigurationSafety)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Missing mandatory JWT secret in production environment");
        }

        @Test
        @DisplayName("Production profile rejects placeholder JWT secret")
        void testProductionRejectsPlaceholderJwtSecret() {
            MockEnvironment env = createValidProdEnv();
            env.setProperty("hyrrapp.jwt.secret", "your_jwt_secret_min_64_hex_chars_here");

            ConfigurationSafetyValidator validator = new ConfigurationSafetyValidator(env);
            assertThatThrownBy(validator::validateConfigurationSafety)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Production environment cannot use placeholder or insecure credentials");
        }

        @Test
        @DisplayName("Production profile rejects in-memory H2 database URL")
        void testProductionRejectsH2DatabaseUrl() {
            MockEnvironment env = createValidProdEnv();
            env.setProperty("spring.datasource.url", "jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1");

            ConfigurationSafetyValidator validator = new ConfigurationSafetyValidator(env);
            assertThatThrownBy(validator::validateConfigurationSafety)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("In-memory H2 database is prohibited in production");
        }

        @Test
        @DisplayName("Production profile rejects disabled Redis distributed locks")
        void testProductionRejectsDisabledRedisLocks() {
            MockEnvironment env = createValidProdEnv();
            env.setProperty("app.redis.enabled", "false");

            ConfigurationSafetyValidator validator = new ConfigurationSafetyValidator(env);
            assertThatThrownBy(validator::validateConfigurationSafety)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Redis-backed distributed locks are required in production");
        }

        @Test
        @DisplayName("Production profile rejects placeholder database password")
        void testProductionRejectsPlaceholderDbPassword() {
            MockEnvironment env = createValidProdEnv();
            env.setProperty("spring.datasource.password", "your_database_password_here");

            ConfigurationSafetyValidator validator = new ConfigurationSafetyValidator(env);
            assertThatThrownBy(validator::validateConfigurationSafety)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Production database password cannot use placeholder credentials");
        }

        @Test
        @DisplayName("Production rejects a missing dedicated billing encryption key")
        void testProductionRejectsMissingDedicatedBillingEncryptionKey() {
            MockEnvironment env = createValidProdEnv();
            env.setProperty("hyrrapp.security.encryption.master-key", "");

            assertThatThrownBy(() -> new ConfigurationSafetyValidator(env).validateConfigurationSafety())
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Missing dedicated KMS/Vault-managed billing encryption key");
        }

        @Test
        @DisplayName("Production rejects reuse of the JWT key as the billing encryption key")
        void testProductionRejectsJwtKeyReuseForBillingEncryption() {
            MockEnvironment env = createValidProdEnv();
            env.setProperty("hyrrapp.security.encryption.master-key", env.getProperty("hyrrapp.jwt.secret"));

            assertThatThrownBy(() -> new ConfigurationSafetyValidator(env).validateConfigurationSafety())
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Billing encryption and JWT signing keys must be distinct");
        }

        @Test
        @DisplayName("Production rejects missing Razorpay credentials without an opt-in required flag")
        void testProductionRejectsMissingRazorpayCredentialsByDefault() {
            MockEnvironment env = createValidProdEnv();
            env.setProperty("hyrrapp.payment.razorpay.key-id", "");

            assertThatThrownBy(() -> new ConfigurationSafetyValidator(env).validateConfigurationSafety())
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Missing mandatory Razorpay Key ID");
        }

        @Test
        @DisplayName("Production profile rejects mock Razorpay Key ID")
        void testProductionRejectsMockRazorpayKeyId() {
            MockEnvironment env = createValidProdEnv();
            env.setProperty("hyrrapp.payment.razorpay.key-id", "rzp_test_mockkey12345");

            ConfigurationSafetyValidator validator = new ConfigurationSafetyValidator(env);
            assertThatThrownBy(validator::validateConfigurationSafety)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Production environment cannot use mock or insecure Razorpay credentials");
        }

        @Test
        @DisplayName("Production profile rejects mock Razorpay Key Secret")
        void testProductionRejectsMockRazorpayKeySecret() {
            MockEnvironment env = createValidProdEnv();
            env.setProperty("hyrrapp.payment.razorpay.key-secret", "mock_secret_key_rzp_12345");

            ConfigurationSafetyValidator validator = new ConfigurationSafetyValidator(env);
            assertThatThrownBy(validator::validateConfigurationSafety)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Production environment cannot use mock or insecure Razorpay secrets");
        }

        @Test
        @DisplayName("Production profile rejects placeholder Razorpay Webhook Secret")
        void testProductionRejectsPlaceholderWebhookSecret() {
            MockEnvironment env = createValidProdEnv();
            env.setProperty("hyrrapp.payment.razorpay.webhook-secret", "your_razorpay_webhook_secret_here");

            ConfigurationSafetyValidator validator = new ConfigurationSafetyValidator(env);
            assertThatThrownBy(validator::validateConfigurationSafety)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Production environment cannot use placeholder or insecure webhook secrets");
        }

        @Test
        @DisplayName("Production profile rejects wildcard CORS origin '*'")
        void testProductionRejectsWildcardCors() {
            MockEnvironment env = createValidProdEnv();
            env.setProperty("hyrrapp.security.cors.allowed-origins", "https://hyrrapp.com,*");

            ConfigurationSafetyValidator validator = new ConfigurationSafetyValidator(env);
            assertThatThrownBy(validator::validateConfigurationSafety)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Wildcard CORS origin '*' is strictly prohibited in production");
        }

        @Test
        @DisplayName("Production profile rejects sensitive Actuator endpoint exposure ('env', 'heapdump', '*')")
        void testProductionRejectsSensitiveActuatorEndpoints() {
            MockEnvironment env = createValidProdEnv();
            env.setProperty("management.endpoints.web.exposure.include", "health,info,env");

            ConfigurationSafetyValidator validator = new ConfigurationSafetyValidator(env);
            assertThatThrownBy(validator::validateConfigurationSafety)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Sensitive actuator endpoint 'env' cannot be exposed in production");
        }

        @Test
        @DisplayName("Test environment accepts test credentials without failing production checks")
        void testNonProductionAcceptsTestCredentials() {
            MockEnvironment env = new MockEnvironment();
            env.setActiveProfiles("test");
            env.setProperty("hyrrapp.jwt.secret", "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970337336763979244226452948404D6351");
            env.setProperty("spring.datasource.url", "jdbc:h2:mem:test");
            env.setProperty("spring.datasource.password", "");
            env.setProperty("hyrrapp.payment.razorpay.key-id", "rzp_test_mockkey12345");

            ConfigurationSafetyValidator validator = new ConfigurationSafetyValidator(env);
            assertThat(validator.isProductionEnvironment()).isFalse();
            assertThatCode(validator::validateConfigurationSafety).doesNotThrowAnyException();
        }
    }

    @Nested
    @DisplayName("1A. Billing encryption bootstrap safety")
    class BillingEncryptionBootstrapSafetyTests {

        @Test
        @DisplayName("Encryption service fails closed when no dedicated key is supplied")
        void testEncryptionServiceRejectsBlankMasterKey() {
            assertThatThrownBy(() -> new DataProtectionEncryptionServiceImpl(""))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("dedicated KMS/Vault-managed billing encryption key is required");
        }

        @Test
        @DisplayName("Encryption service rejects undersized dedicated key material")
        void testEncryptionServiceRejectsShortMasterKey() {
            assertThatThrownBy(() -> new DataProtectionEncryptionServiceImpl("too-short"))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("at least 256 bits");
        }
    }

    // =========================================================================
    // 2. SENSITIVE DATA REDACTION & LOGGING PROTECTION TESTS
    // =========================================================================
    @Nested
    @DisplayName("2. Sensitive Data Redaction & Logging Protection")
    class SensitiveDataLoggingTests {

        @Test
        @DisplayName("Redactor masks passwords in key-value and JSON formats")
        void testPasswordRedaction() {
            String rawLog = "User login attempt with password=superSecretPassword123! from 192.168.1.1";
            String redacted = SensitiveDataRedactor.redact(rawLog);

            assertThat(redacted).doesNotContain("superSecretPassword123!");
            assertThat(redacted).contains("password=[REDACTED]");
        }

        @Test
        @DisplayName("Redactor masks JWT and Bearer authorization tokens")
        void testJwtBearerRedaction() {
            String rawLog = "Incoming request header Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.doNotLeakThisSignature";
            String redacted = SensitiveDataRedactor.redact(rawLog);

            assertThat(redacted).doesNotContain("doNotLeakThisSignature");
            assertThat(redacted).contains("Bearer [REDACTED]");
        }

        @Test
        @DisplayName("Redactor masks credit card primary account numbers (PANs)")
        void testCreditCardRedaction() {
            String rawLog = "Processing card charge for PAN: 4111222233334444 with amount ₹5000";
            String redacted = SensitiveDataRedactor.redact(rawLog);

            assertThat(redacted).doesNotContain("4111222233334444");
            assertThat(redacted).contains("[REDACTED]");
        }

        @Test
        @DisplayName("Redactor masks Razorpay Key IDs and secrets")
        void testRazorpayCredentialRedaction() {
            String rawLog = "Initializing Razorpay adapter with keyId=rzp_live_ABC1234567890XYZ and keySecret=secret_rzp_99999";
            String redacted = SensitiveDataRedactor.redact(rawLog);

            assertThat(redacted).doesNotContain("rzp_live_ABC1234567890XYZ");
            assertThat(redacted).doesNotContain("secret_rzp_99999");
            assertThat(redacted).contains("rzp_****[REDACTED]");
            assertThat(redacted).contains("keySecret=[REDACTED]");
        }

        @Test
        @DisplayName("Exception sanitizer hides database internals and connection errors")
        void testExceptionMessageSanitization() {
            String rawDbError = "org.postgresql.util.PSQLException: Connection refused to jdbc:postgresql://10.0.0.1:5432/hyrrapp with user postgres";
            String sanitized = SensitiveDataRedactor.sanitizeExceptionMessage(rawDbError);

            assertThat(sanitized).doesNotContain("10.0.0.1:5432");
            assertThat(sanitized).doesNotContain("user postgres");
            assertThat(sanitized).isEqualTo("A database operation failed while processing the request");
        }
    }

    // =========================================================================
    // 3. RAZORPAY ADAPTER PRODUCTION CREDENTIAL SAFETY TESTS
    // =========================================================================
    @Nested
    @DisplayName("3. Razorpay Adapter Credential Safety")
    class RazorpayCredentialSafetyTests {

        @Mock private RazorpayHelperService razorpayHelper;
        @Mock private BillingSettingRepository settingRepository;

        @Test
        @DisplayName("In production mode, adapter does NOT fall back to mock key 'rzp_test_mockkey12345'")
        void testAdapterDoesNotFallbackToMockInProduction() {
            when(settingRepository.findBySettingKey("razorpay_environment"))
                    .thenReturn(Optional.of(BillingSettingEntity.builder().settingValue("PRODUCTION").build()));
            when(settingRepository.findBySettingKey("razorpay_key_id")).thenReturn(Optional.empty());
            when(settingRepository.findBySettingKey("razorpay_key_secret")).thenReturn(Optional.empty());

            RazorpayPaymentProviderAdapter adapter = new RazorpayPaymentProviderAdapter(razorpayHelper, settingRepository);

            String keyId = adapter.resolveKeyId();
            String keySecret = adapter.resolveKeySecret();

            assertThat(keyId).isEmpty();
            assertThat(keySecret).isEmpty();
            assertThat(keyId).isNotEqualTo("rzp_test_mockkey12345");
            assertThat(keySecret).isNotEqualTo("mock_secret_key_rzp_12345");
        }

        @Test
        @DisplayName("In test/sandbox mode, adapter provides mock credentials for offline testing")
        void testAdapterProvidesMockInSandbox() {
            when(settingRepository.findBySettingKey("razorpay_environment"))
                    .thenReturn(Optional.of(BillingSettingEntity.builder().settingValue("SANDBOX").build()));
            when(settingRepository.findBySettingKey("razorpay_key_id")).thenReturn(Optional.empty());
            when(settingRepository.findBySettingKey("razorpay_key_secret")).thenReturn(Optional.empty());

            RazorpayPaymentProviderAdapter adapter = new RazorpayPaymentProviderAdapter(razorpayHelper, settingRepository);

            String keyId = adapter.resolveKeyId();
            String keySecret = adapter.resolveKeySecret();

            assertThat(keyId).isEqualTo("rzp_test_mockkey12345");
            assertThat(keySecret).isEqualTo("mock_secret_key_rzp_12345");
        }
    }

    // =========================================================================
    // 4. DOTENV ENVIRONMENT POST PROCESSOR PRECEDENCE TESTS
    // =========================================================================
    @Nested
    @DisplayName("4. Dotenv Environment Post Processor Precedence")
    class DotenvPrecedenceTests {

        @Test
        @DisplayName("In production profile, DotenvEnvironmentPostProcessor skips ambient .env loading")
        void testDotenvProcessorBypassedInProduction() {
            ConfigurableEnvironment env = new StandardEnvironment();
            env.setActiveProfiles("prod");

            DotenvEnvironmentPostProcessor processor = new DotenvEnvironmentPostProcessor();
            processor.postProcessEnvironment(env, mock(SpringApplication.class));

            assertThat(env.getPropertySources().contains("dotenvProperties")).isFalse();
        }

        @Test
        @DisplayName("System environment properties take precedence over dotenv properties")
        void testSystemEnvironmentTakesPrecedence() {
            ConfigurableEnvironment env = new StandardEnvironment();
            env.setActiveProfiles("dev");

            // Seed system environment property
            MutablePropertySources sources = env.getPropertySources();
            sources.addFirst(new MapPropertySource(
                    StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME,
                    Map.of("TEST_VAR", "system_env_value")
            ));

            DotenvEnvironmentPostProcessor processor = new DotenvEnvironmentPostProcessor();
            processor.postProcessEnvironment(env, mock(SpringApplication.class));

            // The property source order must guarantee systemEnvironment is before dotenvProperties
            if (sources.contains("dotenvProperties")) {
                int sysIdx = 0;
                int dotIdx = 0;
                int i = 0;
                for (var ps : sources) {
                    if (ps.getName().equals(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME)) {
                        sysIdx = i;
                    }
                    if (ps.getName().equals("dotenvProperties")) {
                        dotIdx = i;
                    }
                    i++;
                }
                assertThat(sysIdx).isLessThan(dotIdx);
            }
        }
    }

    // =========================================================================
    // 5. BILLING HEALTH INDICATOR & ACTUATOR READINESS TESTS
    // =========================================================================
    @Nested
    @DisplayName("5. Billing Health Indicator & Actuator Readiness")
    class BillingHealthIndicatorTests {

        @Mock private JdbcTemplate jdbcTemplate;
        @Mock private CacheService cacheService;
        @Mock private BillingSettingRepository settingRepository;

        @Test
        @DisplayName("Database UP marks billing health UP and does not leak credentials")
        void testBillingHealth_UpWhenDatabaseUp() {
            when(jdbcTemplate.queryForObject("SELECT 1", Integer.class)).thenReturn(1);
            when(cacheService.isAvailable()).thenReturn(true);
            when(settingRepository.findBySettingKey("razorpay_webhook_secret"))
                    .thenReturn(Optional.of(BillingSettingEntity.builder().settingValue("secret").build()));

            BillingSubsystemHealthIndicator indicator = new BillingSubsystemHealthIndicator(jdbcTemplate);
            // Reflectively or setter-inject dependencies
            org.springframework.test.util.ReflectionTestUtils.setField(indicator, "cacheService", cacheService);
            org.springframework.test.util.ReflectionTestUtils.setField(indicator, "settingRepository", settingRepository);

            Health health = indicator.health();

            assertThat(health.getStatus()).isEqualTo(Status.UP);
            assertThat(health.getDetails().get("database")).isEqualTo("UP");
            assertThat(health.getDetails().get("redis")).isEqualTo("UP");
            assertThat(health.getDetails().get("paymentGatewayConfig")).isEqualTo("CONFIGURED");
            // Verify no secret values are exposed in details
            assertThat(health.getDetails().values()).doesNotContain("secret");
        }

        @Test
        @DisplayName("Database DOWN marks billing health DOWN")
        void testBillingHealth_DownWhenDatabaseDown() {
            when(jdbcTemplate.queryForObject("SELECT 1", Integer.class))
                    .thenThrow(new RuntimeException("Connection timeout"));

            BillingSubsystemHealthIndicator indicator = new BillingSubsystemHealthIndicator(jdbcTemplate);

            Health health = indicator.health();

            assertThat(health.getStatus()).isEqualTo(Status.DOWN);
            assertThat(health.getDetails().get("database")).isEqualTo("DOWN");
        }
    }
}

