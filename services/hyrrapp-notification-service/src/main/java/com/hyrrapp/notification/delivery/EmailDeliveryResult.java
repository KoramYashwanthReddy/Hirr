package com.hyrrapp.notification.delivery;

import com.hyrrapp.notification.entity.NotificationDeliveryRecord;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Module 21 & 22: Truthful Email Delivery Submission, Multi-Provider Failover & Suppression Result Contract.
 *
 * Explicitly distinguishes:
 * - ACCEPTED (provider accepted the submission — NOT inbox delivery confirmation)
 * - SIMULATED_SANDBOX (local/sandbox capture when external provider is disabled)
 * - SUPPRESSED (blocked prior to provider submission or retry by active suppression list or consent withdrawal)
 * - REJECTED (validation or security rejection before provider contact)
 * - RETRYABLE_FAILURE (transient provider outage or rate limit)
 * - PERMANENT_FAILURE (permanent 5xx rejection, invalid credentials, or TLS failure)
 * - UNKNOWN_OUTCOME (read timeout after submission transmission; blind retries and failover blocked)
 * - CONFIRMED_DELIVERED / HARD_BOUNCED / COMPLAINED (downstream webhook-confirmed outcomes)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmailDeliveryResult {

    private Long deliveryRecordId;

    private Long notificationId;

    private Long tenantId;

    private String idempotencyKey;

    private boolean deduplicated;

    private String providerId;

    private String providerMessageId;

    private boolean failoverAttempted;

    private String primaryProviderId;

    private EmailDeliveryErrorCode primaryProviderErrorCode;

    private Long suppressionId;

    private EmailSubmissionState submissionState;

    private NotificationDeliveryRecord.DeliveryStatus legacyStatus;

    private EmailDeliveryErrorCode errorCode;

    private String sanitizedDiagnosticMessage;

    private boolean safelyRetryable;

    private Integer retryAfterSeconds;

    private int attemptCount;

    private String senderIdentityUsed;

    private String maskedRecipient;

    private String templateId;

    private String templateVersion;

    private String correlationId;

    private long latencyMs;

    private Instant processedAt;
}
