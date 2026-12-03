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
    private int loginAttemptsPerAccountPerMinute = 10;
    private int authOtpRequestsPerMinute = 10;
    private int authRecoveryRequestsPerMinute = 10;
    private int authTwoFactorRequestsPerMinute = 10;
    private int passwordChangeRequestsPerMinute = 5;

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

    // Module 33: Job Recruitment, Application, Bulk & Search Tiered Limits
    private int jobMutationRequestsPerMinute = 60;
    private int jobApplicationRequestsPerMinute = 40;
    private int jobBulkRequestsPerMinute = 15;
    private int jobSearchRequestsPerMinute = 300;
    private int jobReadRequestsPerMinute = 600;

    // Module 33: Trusted Proxy Configuration (anti-spoofing)
    private boolean trustForwardedHeaders = false;
    private java.util.List<String> trustedProxies = new java.util.ArrayList<>(java.util.List.of("127.0.0.1", "0:0:0:0:0:0:0:1", "::1"));

    // Module 19: Billing Tiered Rate Limiting, Abuse Prevention & Resource Bounds
    private int billingCheckoutInitiationPerMinute = 15;
    private int billingPaymentVerificationPerMinute = 20;
    private int billingRefundInitiationPerMinute = 10;
    private int billingInvoiceDownloadPerMinute = 30;
    private int billingHistoryPerMinute = 60;
    private int billingAdminOperationsPerMinute = 30;
    private int billingPublicCatalogPerMinute = 120;
    private int billingWebhookIngressPerMinute = 300;
    private int billingExportRequestsPerMinute = 5;
    private int billingMaxRequestBodyBytes = 262_144; // 256 KB
    private int billingMaxPageSize = 100;
    private int billingMaxExportRows = 5000;

    // Module 91: Referral API Security, Input Validation & Abuse Protection Tiered Limits
    private int referralSubmissionRequestsPerMinute = 20;
    private int referralLinkResolutionRequestsPerMinute = 60;
    private int referralRedemptionRequestsPerMinute = 10;
    private int referralExportRequestsPerMinute = 5;
    private int referralWalletHistoryRequestsPerMinute = 60;
    private int referralCandidateLinkGenerationPerMinute = 30;
    private int referralMaxRequestBodyBytes = 262_144; // 256 KB
    private int referralMaxPageSize = 100;
    private int referralMaxExportRows = 5000;
}
