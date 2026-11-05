package com.hyrrapp.notification.workflow;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

/**
 * Module 20: Structured execution result for an authentication, account recovery,
 * recruitment, or administrative email workflow.
 *
 * Truthfully distinguishes notification intent creation, policy/consent evaluation,
 * Module 19 published-template resolution, Module 18 rendering, and actual vs.
 * simulated email delivery status.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmailWorkflowExecutionResult {

    private String workflowKey;

    private String category;

    private String sourceEventType;

    private String notificationType;

    private String communicationPurpose;

    private Long notificationId;

    private Long deliveryRecordId;

    private boolean intentCreated;

    private boolean deduplicated;

    private String policyOutcome;

    private String policyKey;

    private Integer policyVersion;

    private boolean consentAllowed;

    private String templateKey;

    private Integer publishedTemplateVersion;

    private String templateResolutionSource;

    private String resolvedLocale;

    private boolean rendered;

    private String renderedSubject;

    private String contentSha256;

    /**
     * Truthful delivery status:
     * - DELIVERED (real SMTP dispatch succeeded)
     * - SIMULATED_DELIVERY_DISABLED (rendered & recorded, SMTP disabled via hyrrapp.email.enabled=false)
     * - SUPPRESSED_BY_POLICY_OR_CONSENT (blocked by Module 15 consent or Module 17 policy)
     * - SUPPRESSED_NO_OP_TRANSITION (no-op state transition suppressed)
     * - SUPPRESSED_STALE_EVENT (outdated/superseded aggregate version suppressed)
     * - DEDUPLICATED_ALREADY_PROCESSED (duplicate event/idempotency key safely skipped)
     * - FAILED (provider or rendering failure)
     */
    private String workflowDeliveryStatus;

    private String providerMessageId;

    private List<String> strippedConfidentialFields;

    private String constructedActionUrl;

    private String suppressionOrFailureReason;

    private Instant executedAt;
}

