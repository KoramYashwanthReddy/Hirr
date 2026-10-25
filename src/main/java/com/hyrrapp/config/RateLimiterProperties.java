package com.hyrrapp.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.rate-limit")
public class RateLimiterProperties {
    private boolean enabled = true;
    private int requestsPerMinute = 1000;
    private int authRequestsPerMinute = 60;

    // Module 28: Company Verification tiered rate limiting
    private int verificationSubmitRequestsPerMinute = 20;
    private int verificationUploadRequestsPerMinute = 30;
    private int verificationDownloadRequestsPerMinute = 60;
    private int verificationExportRequestsPerMinute = 15;
    private int verificationReportRequestsPerMinute = 120;
    private int verificationBulkRequestsPerMinute = 15;
    private int verificationRecoveryRequestsPerMinute = 20;

    // Module 39: Premium & Pro Abuse Prevention & Rate Limiting
    private int premiumInsightsRequestsPerMinute = 45;
    private int workspaceQuotaConsumeRequestsPerMinute = 60;
    private int adminReconciliationRequestsPerMinute = 20;
    private int subscriptionLifecycleRequestsPerMinute = 30;
}
