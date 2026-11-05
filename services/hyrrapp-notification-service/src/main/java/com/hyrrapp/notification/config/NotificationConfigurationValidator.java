package com.hyrrapp.notification.config;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Arrays;

/**
 * Module 07: Centralized Configuration, Secrets Management & Environment Validation.
 * Validates critical runtime configuration during service bootstrap.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationConfigurationValidator {

    private final Environment environment;
    private final NotificationEmailProperties emailProperties;
    private final NotificationRetentionProperties retentionProperties;

    @Value("${hyrrapp.services.internal-service-key:}")
    private String internalServiceKey;

    @Value("${hyrrapp.jwt.secret:}")
    private String jwtSecret;

    @Value("${spring.datasource.url:}")
    private String datasourceUrl;

    @PostConstruct
    public void validateConfigurationOnStartup() {
        boolean isProdProfile = Arrays.asList(environment.getActiveProfiles()).contains("prod");
        boolean isProductionMode = "PRODUCTION".equalsIgnoreCase(emailProperties.getEnvironmentMode());

        log.info("Bootstrapping HirrApp Notification Service configuration validation [profiles={}, prodProfile={}, environmentMode={}]",
                Arrays.toString(environment.getActiveProfiles()), isProdProfile, emailProperties.getEnvironmentMode());

        // 1. Production Secrets & Credentials Guard
        if (isProdProfile || isProductionMode) {
            if (!StringUtils.hasText(internalServiceKey) || internalServiceKey.contains("default") || internalServiceKey.contains("min-32-chars")) {
                throw new IllegalStateException("CRITICAL_CONFIGURATION_ERROR: In production, hyrrapp.services.internal-service-key must be explicitly supplied and cannot use development placeholder values");
            }
            if (internalServiceKey.length() < 32) {
                throw new IllegalStateException("CRITICAL_CONFIGURATION_ERROR: In production, hyrrapp.services.internal-service-key must be at least 32 characters long");
            }
            if (!StringUtils.hasText(jwtSecret) || jwtSecret.contains("super-secret") || jwtSecret.length() < 32) {
                throw new IllegalStateException("CRITICAL_CONFIGURATION_ERROR: In production, hyrrapp.jwt.secret must be explicitly supplied with a minimum of 256 bits (32 bytes)");
            }
            if (!emailProperties.isRequireTls() || !emailProperties.isVerifyServerCertificate()) {
                throw new IllegalStateException("CRITICAL_CONFIGURATION_ERROR: In production mode, email delivery must require TLS and certificate verification");
            }
            if (emailProperties.isEnabled() && "SENDGRID".equalsIgnoreCase(emailProperties.getProviderId())
                    && emailProperties.isSendgridEnabled() && !StringUtils.hasText(emailProperties.getSendgridApiKey())) {
                throw new IllegalStateException("CRITICAL_CONFIGURATION_ERROR: In production mode with SendGrid enabled, hyrrapp.email.sendgrid-api-key must be explicitly configured");
            }
        }

        // 2. Data Retention Configuration Sanity
        if (retentionProperties.getCompletedNotificationRetentionDays() <= 0) {
            throw new IllegalStateException("INVALID_CONFIGURATION: completedNotificationRetentionDays must be > 0");
        }
        if (retentionProperties.getFailedAndExpiredRetentionDays() <= 0) {
            throw new IllegalStateException("INVALID_CONFIGURATION: failedAndExpiredRetentionDays must be > 0");
        }
        if (retentionProperties.getCleanupBatchSize() <= 0 || retentionProperties.getCleanupBatchSize() > 10000) {
            throw new IllegalStateException("INVALID_CONFIGURATION: cleanupBatchSize must be between 1 and 10,000");
        }

        // 3. Email Delivery Configuration Sanity when enabled
        if (emailProperties.isEnabled()) {
            if (!StringUtils.hasText(emailProperties.getFrom()) || !emailProperties.getFrom().contains("@")) {
                throw new IllegalStateException("INVALID_CONFIGURATION: hyrrapp.email.from must be a valid email address when email delivery is enabled");
            }
            if (!StringUtils.hasText(emailProperties.getVerifiedDomain())) {
                throw new IllegalStateException("INVALID_CONFIGURATION: hyrrapp.email.verified-domain cannot be blank when email delivery is enabled");
            }
        }

        log.info("Configuration validation successfully passed for HirrApp Notification Service");
    }
}

