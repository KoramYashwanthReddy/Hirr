package com.hyrrapp.modules.company.security;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Enterprise security, rate limiting, and data retention configuration properties (Module 28).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Component
@ConfigurationProperties(prefix = "hirr.verification.security")
public class VerificationSecurityProperties {

    @Builder.Default
    private boolean strictTenantEnforcement = true;

    @Builder.Default
    private int maxSearchQueryLength = 100;

    @Builder.Default
    private int maxPageSize = 100;

    @Builder.Default
    private int exportMaxRows = 5000;

    @Builder.Default
    private int exportRetentionDays = 7;

    @Builder.Default
    private int completedJobRetentionDays = 30;

    @Builder.Default
    private int deadLetteredJobRetentionDays = 90;

    @Builder.Default
    private int syncEventRetentionDays = 60;

    @Builder.Default
    private int quarantinedDocRetentionDays = 7;

    @Builder.Default
    private boolean automatedRetentionEnabled = true;

    @Builder.Default
    private String retentionCron = "0 0 2 * * *"; // Daily at 2 AM
}
