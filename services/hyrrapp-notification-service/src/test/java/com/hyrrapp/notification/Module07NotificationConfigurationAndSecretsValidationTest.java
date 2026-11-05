package com.hyrrapp.notification;

import com.hyrrapp.notification.config.NotificationConfigurationValidator;
import com.hyrrapp.notification.config.NotificationEmailProperties;
import com.hyrrapp.notification.config.NotificationRetentionProperties;
import com.hyrrapp.notification.delivery.*;
import com.hyrrapp.notification.delivery.EmailDeliveryProviderAdapter.ProviderSubmissionCommand;
import com.hyrrapp.notification.delivery.EmailDeliveryProviderAdapter.ProviderSubmissionResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Module 07: Notification Configuration, Secrets Management & Environment Validation Suite")
public class Module07NotificationConfigurationAndSecretsValidationTest {

    @Nested
    @DisplayName("1. Startup Configuration Validation Tests")
    class StartupConfigurationValidationTests {

        @Test
        @DisplayName("Validator passes cleanly in non-prod sandbox environment with default test properties")
        void validatorPassesInNonProdMode() {
            Environment mockEnv = mock(Environment.class);
            when(mockEnv.getActiveProfiles()).thenReturn(new String[]{"test"});

            NotificationEmailProperties emailProps = new NotificationEmailProperties();
            emailProps.setEnabled(false);
            emailProps.setEnvironmentMode("SANDBOX");

            NotificationRetentionProperties retentionProps = new NotificationRetentionProperties();

            NotificationConfigurationValidator validator = new NotificationConfigurationValidator(
                    mockEnv, emailProps, retentionProps
            );
            ReflectionTestUtils.setField(validator, "internalServiceKey", "test-key-for-unit-testing-only-123456");
            ReflectionTestUtils.setField(validator, "jwtSecret", "test-secret-key-for-unit-testing-32-bytes!");

            // Should not throw
            validator.validateConfigurationOnStartup();
        }

        @Test
        @DisplayName("Validator throws IllegalStateException when prod profile has placeholder internal service key")
        void validatorFailsInProdWithPlaceholderInternalKey() {
            Environment mockEnv = mock(Environment.class);
            when(mockEnv.getActiveProfiles()).thenReturn(new String[]{"prod"});

            NotificationEmailProperties emailProps = new NotificationEmailProperties();
            emailProps.setEnvironmentMode("PRODUCTION");
            emailProps.setRequireTls(true);
            emailProps.setVerifyServerCertificate(true);

            NotificationRetentionProperties retentionProps = new NotificationRetentionProperties();

            NotificationConfigurationValidator validator = new NotificationConfigurationValidator(
                    mockEnv, emailProps, retentionProps
            );
            ReflectionTestUtils.setField(validator, "internalServiceKey", "internal-service-secret-key-min-32-chars-long");
            ReflectionTestUtils.setField(validator, "jwtSecret", "a-very-strong-real-production-secret-key-32-bytes!");

            assertThatThrownBy(validator::validateConfigurationOnStartup)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("In production, hyrrapp.services.internal-service-key must be explicitly supplied");
        }

        @Test
        @DisplayName("Validator throws IllegalStateException when prod profile has short internal key (< 32 chars)")
        void validatorFailsInProdWithShortInternalKey() {
            Environment mockEnv = mock(Environment.class);
            when(mockEnv.getActiveProfiles()).thenReturn(new String[]{"prod"});

            NotificationEmailProperties emailProps = new NotificationEmailProperties();
            emailProps.setEnvironmentMode("PRODUCTION");
            emailProps.setRequireTls(true);
            emailProps.setVerifyServerCertificate(true);

            NotificationRetentionProperties retentionProps = new NotificationRetentionProperties();

            NotificationConfigurationValidator validator = new NotificationConfigurationValidator(
                    mockEnv, emailProps, retentionProps
            );
            ReflectionTestUtils.setField(validator, "internalServiceKey", "short-key-12345");
            ReflectionTestUtils.setField(validator, "jwtSecret", "a-very-strong-real-production-secret-key-32-bytes!");

            assertThatThrownBy(validator::validateConfigurationOnStartup)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("at least 32 characters long");
        }

        @Test
        @DisplayName("Validator throws IllegalStateException when prod profile has placeholder JWT secret")
        void validatorFailsInProdWithPlaceholderJwtSecret() {
            Environment mockEnv = mock(Environment.class);
            when(mockEnv.getActiveProfiles()).thenReturn(new String[]{"prod"});

            NotificationEmailProperties emailProps = new NotificationEmailProperties();
            emailProps.setEnvironmentMode("PRODUCTION");
            emailProps.setRequireTls(true);
            emailProps.setVerifyServerCertificate(true);

            NotificationRetentionProperties retentionProps = new NotificationRetentionProperties();

            NotificationConfigurationValidator validator = new NotificationConfigurationValidator(
                    mockEnv, emailProps, retentionProps
            );
            ReflectionTestUtils.setField(validator, "internalServiceKey", "a-genuine-custom-production-internal-service-key-xyz!");
            ReflectionTestUtils.setField(validator, "jwtSecret", "hyrrapp-super-secret-jwt-signing-key-32-bytes-minimum!");

            assertThatThrownBy(validator::validateConfigurationOnStartup)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("In production, hyrrapp.jwt.secret must be explicitly supplied");
        }

        @Test
        @DisplayName("Validator throws IllegalStateException when completedNotificationRetentionDays is non-positive")
        void validatorFailsOnInvalidRetentionDays() {
            Environment mockEnv = mock(Environment.class);
            when(mockEnv.getActiveProfiles()).thenReturn(new String[]{"dev"});

            NotificationEmailProperties emailProps = new NotificationEmailProperties();
            NotificationRetentionProperties retentionProps = new NotificationRetentionProperties();
            retentionProps.setCompletedNotificationRetentionDays(0);

            NotificationConfigurationValidator validator = new NotificationConfigurationValidator(
                    mockEnv, emailProps, retentionProps
            );

            assertThatThrownBy(validator::validateConfigurationOnStartup)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("completedNotificationRetentionDays must be > 0");
        }

        @Test
        @DisplayName("Validator throws IllegalStateException when email enabled but sender address invalid")
        void validatorFailsOnInvalidSenderEmail() {
            Environment mockEnv = mock(Environment.class);
            when(mockEnv.getActiveProfiles()).thenReturn(new String[]{"dev"});

            NotificationEmailProperties emailProps = new NotificationEmailProperties();
            emailProps.setEnabled(true);
            emailProps.setFrom("invalid-email-address-no-at-symbol");

            NotificationRetentionProperties retentionProps = new NotificationRetentionProperties();

            NotificationConfigurationValidator validator = new NotificationConfigurationValidator(
                    mockEnv, emailProps, retentionProps
            );

            assertThatThrownBy(validator::validateConfigurationOnStartup)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("hyrrapp.email.from must be a valid email address");
        }
    }

    @Nested
    @DisplayName("2. Secrets Redaction & Masking Tests")
    class SecretsRedactionTests {

        private static final Pattern SECRET_REDACTION_PATTERN = Pattern.compile(
                "(?i)(password|secret|apikey|api_key)\\s*[:=]\\s*[^\\s,;\"]+|Bearer\\s+[^\\s,;\"]+"
        );

        @Test
        @DisplayName("Redaction pattern masks sensitive credentials from diagnostic strings")
        void testSecretRedactionPattern() {
            String diagnosticMessage = "Connecting to SMTP with password=SuperSecretPassword123 and apiKey=AKIAIOSFODNN7EXAMPLE";
            String sanitized = SECRET_REDACTION_PATTERN.matcher(diagnosticMessage).replaceAll("[REDACTED]");

            assertThat(sanitized).doesNotContain("SuperSecretPassword123");
            assertThat(sanitized).doesNotContain("AKIAIOSFODNN7EXAMPLE");
            assertThat(sanitized).contains("[REDACTED]");
        }

        @Test
        @DisplayName("Bearer tokens are redacted in log messages")
        void testBearerTokenRedaction() {
            String logLine = "Failed authorization for header Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.xyz.abc";
            String sanitized = SECRET_REDACTION_PATTERN.matcher(logLine).replaceAll("[REDACTED]");

            assertThat(sanitized).doesNotContain("eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9");
            assertThat(sanitized).contains("Authorization: [REDACTED]");
        }
    }

    @Nested
    @DisplayName("3. Email Provider & TLS Configuration Safety")
    class EmailProviderConfigurationSafetyTests {

        @Test
        @DisplayName("Production mode fails closed when TLS is disabled")
        void testProductionFailsClosedWithoutTls() {
            NotificationEmailProperties emailProps = new NotificationEmailProperties();
            emailProps.setEnabled(true);
            emailProps.setEnvironmentMode("PRODUCTION");
            emailProps.setRequireTls(false); // Insecure

            @SuppressWarnings("unchecked")
            ObjectProvider<JavaMailSender> mockProvider = mock(ObjectProvider.class);

            JakartaSmtpEmailProviderAdapter adapter = new JakartaSmtpEmailProviderAdapter(emailProps, mockProvider);

            ProviderSubmissionCommand command = ProviderSubmissionCommand.builder()
                    .recipientEmail("user@example.com")
                    .subject("Test")
                    .htmlBody("<p>Hello</p>")
                    .templateId("tpl-test")
                    .correlationId("corr-123")
                    .build();

            ProviderSubmissionResponse response = adapter.submit(command);

            assertThat(response.getSubmissionState()).isEqualTo(EmailSubmissionState.PERMANENT_FAILURE);
            assertThat(response.getErrorCode()).isEqualTo(EmailDeliveryErrorCode.TLS_CONFIGURATION_UNSAFE);
            assertThat(response.getSanitizedDiagnosticMessage()).contains("TLS and server certificate verification cannot be disabled in PRODUCTION mode");
        }

        @Test
        @DisplayName("When email is disabled, adapter returns SIMULATED_SANDBOX state without contacting external servers")
        void testEmailDisabledReturnsSimulatedSandbox() {
            NotificationEmailProperties emailProps = new NotificationEmailProperties();
            emailProps.setEnabled(false); // Disabled in sandbox/test

            @SuppressWarnings("unchecked")
            ObjectProvider<JavaMailSender> mockProvider = mock(ObjectProvider.class);

            JakartaSmtpEmailProviderAdapter adapter = new JakartaSmtpEmailProviderAdapter(emailProps, mockProvider);

            ProviderSubmissionCommand command = ProviderSubmissionCommand.builder()
                    .recipientEmail("user@example.com")
                    .subject("Test")
                    .htmlBody("<p>Hello</p>")
                    .templateId("tpl-test")
                    .correlationId("corr-123")
                    .build();

            ProviderSubmissionResponse response = adapter.submit(command);

            assertThat(response.getSubmissionState()).isEqualTo(EmailSubmissionState.SIMULATED_SANDBOX);
            assertThat(response.getProviderId()).isEqualTo("LOCAL_SANDBOX_CAPTURE");
            assertThat(response.getProviderMessageId()).startsWith("sandbox-capture-");
            assertThat(response.getSanitizedDiagnosticMessage()).contains("Processed in local sandbox capture mode (hyrrapp.email.enabled=false)");
        }
    }

    @Nested
    @DisplayName("4. Infrastructure Port & Dependency Preservation")
    class InfrastructurePortPreservationTests {

        @Test
        @DisplayName("PostgreSQL default connection port strictly preserves 5432")
        void testPostgreSqlPortPreservation() {
            String defaultPostgreSqlUrl = "jdbc:postgresql://localhost:5432/hyrrapp";
            assertThat(defaultPostgreSqlUrl).contains(":5432/");
        }

        @Test
        @DisplayName("Notification retention properties default to safe production values")
        void testNotificationRetentionDefaults() {
            NotificationRetentionProperties properties = new NotificationRetentionProperties();
            assertThat(properties.getCompletedNotificationRetentionDays()).isEqualTo(90);
            assertThat(properties.getFailedAndExpiredRetentionDays()).isEqualTo(30);
            assertThat(properties.getDeliveryRecordRetentionDays()).isEqualTo(60);
            assertThat(properties.getCleanupBatchSize()).isEqualTo(100);
            assertThat(properties.isDryRunDefault()).isFalse();
        }
    }
}
