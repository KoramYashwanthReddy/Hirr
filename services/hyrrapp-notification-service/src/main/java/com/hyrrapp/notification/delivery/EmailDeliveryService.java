package com.hyrrapp.notification.delivery;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.notification.config.NotificationEmailProperties;
import com.hyrrapp.notification.delivery.EmailDeliveryProviderAdapter.ProviderSubmissionCommand;
import com.hyrrapp.notification.delivery.EmailDeliveryProviderAdapter.ProviderSubmissionResponse;
import com.hyrrapp.notification.delivery.EmailSuppressionAndRecoveryService.SuppressionEvaluationResult;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationDeliveryRecord;
import com.hyrrapp.notification.repository.NotificationDeliveryRecordRepository;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

/**
 * Module 21 & 22: Authoritative Email Delivery, Multi-Provider Failover,
 * Pre-Send Suppression Enforcement & Bounded Recovery Service.
 *
 * Enforces:
 * - Strict separation between notification creation, rendering, and delivery submission.
 * - Pre-send and pre-retry recipient suppression checks (HARD_BOUNCE, SPAM_COMPLAINT,
 *   SOFT_BOUNCE_THRESHOLD_EXCEEDED, MANUAL_ADMIN, CONSENT_WITHDRAWN).
 * - Short database transactions before and after external provider I/O (never holding a DB TX open during SMTP calls).
 * - Deterministic multi-provider failover ONLY for eligible transient failures
 *   (CONNECTION_TIMEOUT_BEFORE_SEND, TEMPORARY_PROVIDER_OUTAGE, PROVIDER_RATE_LIMITED)
 *   and NEVER for UNKNOWN_OUTCOME, INVALID_PROVIDER_CREDENTIALS, or permanent validation failures.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailDeliveryService {

    private static final Pattern HEADER_INJECTION_PATTERN = Pattern.compile("[\\r\\n\\u0000-\\u001F\\u007F]");
    private static final Pattern UNRESOLVED_PLACEHOLDER_PATTERN = Pattern.compile("\\{\\{[^}]+}}");

    private final NotificationEmailProperties emailProperties;
    private final NotificationDeliveryRecordRepository deliveryRecordRepository;
    private final EmailDeliveryProviderAdapter providerAdapter;
    private final SenderAuthenticationAndDnsVerifier senderVerifier;
    private final EmailSuppressionAndRecoveryService suppressionAndRecoveryService;
    private final PlatformTransactionManager transactionManager;

    @Autowired(required = false)
    private com.hyrrapp.notification.delivery.registry.EmailProviderRouter providerRouter;

    /**
     * Optional secondary provider adapter for multi-provider failover.
     * In default single-provider deployments this remains null and operational health
     * truthfully reports multi-provider failover as BLOCKED_SECONDARY_PROVIDER_NOT_CONFIGURED.
     */
    private volatile EmailDeliveryProviderAdapter secondaryProviderAdapter;
    private volatile EmailDeliveryProviderAdapter primaryProviderOverrideForTesting;

    // Bounded-cardinality operational metrics (zero PII / email / user labels)
    private final AtomicLong metricSubmissionAttempts = new AtomicLong();
    private final AtomicLong metricProviderAccepted = new AtomicLong();
    private final AtomicLong metricSandboxSimulated = new AtomicLong();
    private final AtomicLong metricRejectedRequests = new AtomicLong();
    private final AtomicLong metricSuppressedRequests = new AtomicLong();
    private final AtomicLong metricRetryableFailures = new AtomicLong();
    private final AtomicLong metricPermanentFailures = new AtomicLong();
    private final AtomicLong metricUnknownOutcomes = new AtomicLong();
    private final AtomicLong metricRateLimited = new AtomicLong();
    private final AtomicLong metricFailoverAttempts = new AtomicLong();
    private final AtomicLong metricFailoverSuccesses = new AtomicLong();
    private final AtomicLong metricRecoveryAttempts = new AtomicLong();
    private final AtomicLong metricTotalLatencyMs = new AtomicLong();

    public void registerSecondaryProviderAdapter(EmailDeliveryProviderAdapter secondaryAdapter) {
        this.secondaryProviderAdapter = secondaryAdapter;
    }

    public void registerPrimaryProviderOverrideForTesting(EmailDeliveryProviderAdapter primaryOverride) {
        this.primaryProviderOverrideForTesting = primaryOverride;
    }

    public EmailDeliveryProviderAdapter getSecondaryProviderAdapter() {
        return this.secondaryProviderAdapter;
    }

    /**
     * Validates, checks suppression, reserves, submits (with safe multi-provider failover outside DB TX),
     * and records an email delivery request.
     */
    public EmailDeliveryResult submitDelivery(EmailDeliveryRequest request) {
        metricSubmissionAttempts.incrementAndGet();

        // 1. Validate request syntax, sender, headers, size, and placeholders before touching the provider
        ValidationOutcome validation = validateRequest(request);
        if (!validation.valid) {
            metricRejectedRequests.incrementAndGet();
            return recordRejectedSubmission(request, validation.errorCode, validation.diagnosticMessage);
        }

        String normRecipient = request.getRecipientEmail().trim().toLowerCase(Locale.ROOT);
        String resolvedFrom = StringUtils.hasText(request.getRequestedFromAddress())
                ? request.getRequestedFromAddress().trim().toLowerCase(Locale.ROOT)
                : emailProperties.getFrom();
        String resolvedFromName = StringUtils.hasText(request.getRequestedFromName())
                ? request.getRequestedFromName().trim()
                : emailProperties.getFromName();
        String resolvedReplyTo = StringUtils.hasText(request.getRequestedReplyToAddress())
                ? request.getRequestedReplyToAddress().trim().toLowerCase(Locale.ROOT)
                : emailProperties.getReplyTo();

        String idempKey = StringUtils.hasText(request.getIdempotencyKey())
                ? request.getIdempotencyKey().trim()
                : "deliv-" + UUID.randomUUID();
        String payloadSha256 = computePayloadSha256(normRecipient, request.getSubject(), request.getHtmlBody());

        // 2. Module 22 Pre-Send Recipient Suppression Check (before contacting any provider)
        SuppressionEvaluationResult suppressionEval = suppressionAndRecoveryService.evaluateSuppression(
                normRecipient, request.getTenantId(), request.getEmailType());
        if (suppressionEval.isSuppressed()) {
            metricSuppressedRequests.incrementAndGet();
            TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
            NotificationDeliveryRecord suppressedRec = txTemplate.execute(status ->
                    persistSuppressedDeliveryRecord(request, normRecipient, resolvedFrom, idempKey, payloadSha256, suppressionEval));
            return EmailDeliveryResult.builder()
                    .deliveryRecordId(suppressedRec != null ? suppressedRec.getId() : null)
                    .notificationId(request.getNotificationId())
                    .tenantId(request.getTenantId())
                    .idempotencyKey(idempKey)
                    .deduplicated(false)
                    .providerId("SUPPRESSION_GATE")
                    .suppressionId(suppressionEval.getSuppressionId())
                    .submissionState(EmailSubmissionState.SUPPRESSED)
                    .legacyStatus(NotificationDeliveryRecord.DeliveryStatus.SUPPRESSED)
                    .errorCode(suppressionEval.getErrorCode())
                    .sanitizedDiagnosticMessage(suppressionEval.getDiagnosticMessage())
                    .safelyRetryable(false)
                    .attemptCount(0)
                    .senderIdentityUsed(resolvedFrom)
                    .maskedRecipient(maskEmail(normRecipient))
                    .templateId(request.getTemplateId())
                    .templateVersion(request.getTemplateVersion())
                    .correlationId(request.getCorrelationId())
                    .latencyMs(0L)
                    .processedAt(Instant.now())
                    .build();
        }

        // 3. Step 1 (Short DB Transaction): Check idempotency and reserve record in SUBMISSION_IN_PROGRESS
        TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
        ReservationOutcome reservation = txTemplate.execute(status ->
                reserveOrDeduplicate(request, normRecipient, resolvedFrom, idempKey, payloadSha256));

        if (reservation == null) {
            throw new IllegalStateException("Failed to reserve delivery record");
        }
        if (reservation.immediateResult != null) {
            return reservation.immediateResult;
        }

        Long recordId = reservation.reservedRecord.getId();
        int currentAttempt = reservation.reservedRecord.getAttemptCount();

        // 4. Step 2 (OUTSIDE DB Transaction): Contact primary provider adapter + evaluate safe failover
        ProviderSubmissionCommand providerCmd = ProviderSubmissionCommand.builder()
                .deliveryRequestId(String.valueOf(recordId))
                .fromAddress(resolvedFrom)
                .fromName(resolvedFromName)
                .replyToAddress(resolvedReplyTo)
                .recipientEmail(normRecipient)
                .subject(request.getSubject())
                .plainTextBody(request.getPlainTextBody())
                .htmlBody(request.getHtmlBody())
                .correlationId(request.getCorrelationId())
                .templateId(request.getTemplateId())
                .templateVersion(request.getTemplateVersion())
                .safeHeaders(request.getCustomHeaders())
                .build();

        RoutingExecutionOutcome routed = executeWithSafeFailover(providerCmd);

        // 5. Step 3 (Short DB Transaction): Persist observed provider outcome truthfully
        try {
            NotificationDeliveryRecord updated = txTemplate.execute(status ->
                    finalizeDeliveryRecord(recordId, routed.finalResponse));
            EmailDeliveryResult result = toDeliveryResult(updated, routed.finalResponse, false);
            result.setFailoverAttempted(routed.failoverAttempted);
            result.setPrimaryProviderId(routed.primaryProviderId);
            result.setPrimaryProviderErrorCode(routed.primaryErrorCode);
            return result;
        } catch (Exception persistenceEx) {
            log.error("Persistence failure after provider submission [recordId={}, providerState={}, providerMsgId={}]: {}",
                    recordId, routed.finalResponse.getSubmissionState(), routed.finalResponse.getProviderMessageId(),
                    persistenceEx.getMessage());
            return EmailDeliveryResult.builder()
                    .deliveryRecordId(recordId)
                    .notificationId(request.getNotificationId())
                    .tenantId(request.getTenantId())
                    .idempotencyKey(idempKey)
                    .deduplicated(false)
                    .providerId(routed.finalResponse.getProviderId())
                    .providerMessageId(routed.finalResponse.getProviderMessageId())
                    .failoverAttempted(routed.failoverAttempted)
                    .primaryProviderId(routed.primaryProviderId)
                    .primaryProviderErrorCode(routed.primaryErrorCode)
                    .submissionState(routed.finalResponse.getSubmissionState())
                    .errorCode(EmailDeliveryErrorCode.LOCAL_PERSISTENCE_FAILURE)
                    .sanitizedDiagnosticMessage("Provider returned " + routed.finalResponse.getSubmissionState()
                            + " [msgId=" + routed.finalResponse.getProviderMessageId()
                            + "], but local outcome persistence encountered an error")
                    .safelyRetryable(false)
                    .attemptCount(currentAttempt)
                    .senderIdentityUsed(resolvedFrom)
                    .maskedRecipient(maskEmail(normRecipient))
                    .templateId(request.getTemplateId())
                    .templateVersion(request.getTemplateVersion())
                    .correlationId(request.getCorrelationId())
                    .latencyMs(routed.finalResponse.getLatencyMs())
                    .processedAt(Instant.now())
                    .build();
        }
    }

    /**
     * Module 22: Bounded, Safe Delivery Recovery for a RETRYABLE_FAILURE record.
     * Re-evaluates recipient suppression and Module 15 consent immediately prior to retry,
     * blocks UNKNOWN_OUTCOME or terminal states, and respects maxRetries.
     */
    public EmailDeliveryResult attemptSafeDeliveryRecovery(
            Long deliveryRecordId,
            String htmlBody,
            String plainTextBody) {

        metricRecoveryAttempts.incrementAndGet();
        NotificationDeliveryRecord record = deliveryRecordRepository.findById(deliveryRecordId)
                .orElseThrow(() -> new ResourceNotFoundException("NotificationDeliveryRecord", "id", deliveryRecordId));

        SuppressionEvaluationResult preRetryEval = suppressionAndRecoveryService.verifyAndPrepareForRetry(record);
        if (preRetryEval.isSuppressed()) {
            NotificationDeliveryRecord refreshed = deliveryRecordRepository.findById(deliveryRecordId).orElse(record);
            return EmailDeliveryResult.builder()
                    .deliveryRecordId(refreshed.getId())
                    .notificationId(refreshed.getNotificationId())
                    .tenantId(refreshed.getTenantId())
                    .idempotencyKey(refreshed.getIdempotencyKey())
                    .deduplicated(false)
                    .providerId(refreshed.getProviderId())
                    .providerMessageId(refreshed.getProviderMessageId())
                    .suppressionId(preRetryEval.getSuppressionId())
                    .submissionState(parseSubmissionState(refreshed.getSubmissionState(), refreshed.getStatus()))
                    .legacyStatus(refreshed.getStatus())
                    .errorCode(preRetryEval.getErrorCode())
                    .sanitizedDiagnosticMessage(preRetryEval.getDiagnosticMessage())
                    .safelyRetryable(false)
                    .attemptCount(refreshed.getAttemptCount())
                    .senderIdentityUsed(refreshed.getSenderIdentity())
                    .maskedRecipient(maskEmail(refreshed.getRecipientEmail()))
                    .templateId(refreshed.getTemplateId())
                    .templateVersion(refreshed.getTemplateVersion())
                    .correlationId(refreshed.getCorrelationId())
                    .processedAt(Instant.now())
                    .build();
        }

        // Reserve retry attempt in short DB transaction
        TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
        txTemplate.executeWithoutResult(status -> {
            NotificationDeliveryRecord r = deliveryRecordRepository.findById(deliveryRecordId).orElseThrow();
            r.setAttemptCount(r.getAttemptCount() + 1);
            r.setSubmissionState(EmailSubmissionState.SUBMISSION_IN_PROGRESS.name());
            r.setLastAttemptAt(LocalDateTime.now());
            deliveryRecordRepository.save(r);
        });

        ProviderSubmissionCommand retryCmd = ProviderSubmissionCommand.builder()
                .deliveryRequestId(String.valueOf(record.getId()))
                .fromAddress(StringUtils.hasText(record.getSenderIdentity()) ? record.getSenderIdentity() : emailProperties.getFrom())
                .fromName(emailProperties.getFromName())
                .replyToAddress(emailProperties.getReplyTo())
                .recipientEmail(record.getRecipientEmail())
                .subject(StringUtils.hasText(record.getSubject()) ? record.getSubject() : "HirrApp Notification")
                .plainTextBody(StringUtils.hasText(plainTextBody) ? plainTextBody : "HirrApp notification recovery message")
                .htmlBody(StringUtils.hasText(htmlBody) ? htmlBody : "<p>HirrApp notification recovery message</p>")
                .correlationId(record.getCorrelationId())
                .templateId(record.getTemplateId())
                .templateVersion(record.getTemplateVersion())
                .build();

        RoutingExecutionOutcome routed = executeWithSafeFailover(retryCmd);

        NotificationDeliveryRecord updated = txTemplate.execute(status ->
                finalizeDeliveryRecord(deliveryRecordId, routed.finalResponse));
        EmailDeliveryResult result = toDeliveryResult(updated, routed.finalResponse, false);
        result.setFailoverAttempted(routed.failoverAttempted);
        result.setPrimaryProviderId(routed.primaryProviderId);
        result.setPrimaryProviderErrorCode(routed.primaryErrorCode);
        return result;
    }

    private static class RoutingExecutionOutcome {
        final ProviderSubmissionResponse finalResponse;
        final boolean failoverAttempted;
        final String primaryProviderId;
        final EmailDeliveryErrorCode primaryErrorCode;

        RoutingExecutionOutcome(
                ProviderSubmissionResponse finalResponse,
                boolean failoverAttempted,
                String primaryProviderId,
                EmailDeliveryErrorCode primaryErrorCode) {
            this.finalResponse = finalResponse;
            this.failoverAttempted = failoverAttempted;
            this.primaryProviderId = primaryProviderId;
            this.primaryErrorCode = primaryErrorCode;
        }
    }

    private RoutingExecutionOutcome executeWithSafeFailover(ProviderSubmissionCommand providerCmd) {
        EmailDeliveryProviderAdapter activePrimary = primaryProviderOverrideForTesting;
        EmailDeliveryProviderAdapter activeSecondary = secondaryProviderAdapter;

        if (activePrimary == null && providerRouter != null) {
            com.hyrrapp.notification.delivery.registry.EmailProviderRouter.RoutingDecision decision =
                    providerRouter.resolveProviders(providerCmd, null);
            if (decision.isEligible()) {
                activePrimary = decision.getPrimaryAdapter();
                if (activeSecondary == null) {
                    activeSecondary = decision.getSecondaryAdapter();
                }
            } else {
                ProviderSubmissionResponse rejection = ProviderSubmissionResponse.builder()
                        .providerId("ROUTER")
                        .submissionState(EmailSubmissionState.PERMANENT_FAILURE)
                        .errorCode(EmailDeliveryErrorCode.TEMPORARY_PROVIDER_OUTAGE)
                        .sanitizedDiagnosticMessage(decision.getRejectionReason())
                        .safelyRetryable(false)
                        .build();
                return new RoutingExecutionOutcome(rejection, false, "ROUTER", EmailDeliveryErrorCode.TEMPORARY_PROVIDER_OUTAGE);
            }
        }

        if (activePrimary == null) {
            activePrimary = providerAdapter;
        }

        ProviderSubmissionResponse primaryResponse = activePrimary.submit(providerCmd);
        updateMetricsForProviderResponse(primaryResponse);

        String primaryId = primaryResponse.getProviderId();
        EmailDeliveryErrorCode primaryErr = primaryResponse.getErrorCode();

        // Evaluate whether deterministic failover to a secondary provider is permitted and safe:
        // 1. Failover is enabled in configuration
        // 2. A secondary provider adapter is genuinely registered
        // 3. Primary outcome is RETRYABLE_FAILURE (NEVER UNKNOWN_OUTCOME or PERMANENT_FAILURE)
        // 4. Primary error code is explicitly failover-eligible
        boolean eligibleForFailover = emailProperties.isFailoverEnabled()
                && activeSecondary != null
                && primaryResponse.getSubmissionState() == EmailSubmissionState.RETRYABLE_FAILURE
                && primaryErr != null
                && primaryErr.isSafelyFailoverEligible();

        if (!eligibleForFailover) {
            return new RoutingExecutionOutcome(primaryResponse, false, primaryId, primaryErr);
        }

        metricFailoverAttempts.incrementAndGet();
        log.warn("Primary email provider '{}' failed with failover-eligible error {} [deliveryRequestId={}]; failing over to secondary provider '{}'",
                primaryId, primaryErr, providerCmd.getDeliveryRequestId(), activeSecondary.getProviderId());

        ProviderSubmissionResponse secondaryResponse = activeSecondary.submit(providerCmd);
        updateMetricsForProviderResponse(secondaryResponse);
        if (secondaryResponse.getSubmissionState() == EmailSubmissionState.ACCEPTED
                || secondaryResponse.getSubmissionState() == EmailSubmissionState.SIMULATED_SANDBOX
                || secondaryResponse.getSubmissionState() == EmailSubmissionState.CONFIRMED_DELIVERED) {
            metricFailoverSuccesses.incrementAndGet();
        }

        return new RoutingExecutionOutcome(secondaryResponse, true, primaryId, primaryErr);
    }

    /**
     * Retrieves a delivery result with strict tenant isolation enforcement.
     */
    public EmailDeliveryResult getDeliveryStatus(
            Long deliveryRecordId,
            Long callerTenantId,
            boolean isPrivilegedAdminOrInternal) {

        NotificationDeliveryRecord record = deliveryRecordRepository.findById(deliveryRecordId)
                .orElseThrow(() -> new ResourceNotFoundException("NotificationDeliveryRecord", "id", deliveryRecordId));

        if (!isPrivilegedAdminOrInternal && record.getTenantId() != null) {
            if (callerTenantId == null || !record.getTenantId().equals(callerTenantId)) {
                throw new AccessDeniedException(
                        "Cross-tenant access to email delivery record " + deliveryRecordId + " is denied");
            }
        }

        EmailSubmissionState subState = parseSubmissionState(record.getSubmissionState(), record.getStatus());
        EmailDeliveryErrorCode errCode = parseErrorCode(record.getErrorCode());

        return EmailDeliveryResult.builder()
                .deliveryRecordId(record.getId())
                .notificationId(record.getNotificationId())
                .tenantId(record.getTenantId())
                .idempotencyKey(record.getIdempotencyKey())
                .deduplicated(false)
                .providerId(record.getProviderId())
                .providerMessageId(record.getProviderMessageId())
                .submissionState(subState)
                .legacyStatus(record.getStatus())
                .errorCode(errCode)
                .sanitizedDiagnosticMessage(record.getFailureReason())
                .safelyRetryable(errCode.isSafelyRetryable())
                .attemptCount(record.getAttemptCount())
                .senderIdentityUsed(record.getSenderIdentity())
                .maskedRecipient(maskEmail(record.getRecipientEmail()))
                .templateId(record.getTemplateId())
                .templateVersion(record.getTemplateVersion())
                .correlationId(record.getCorrelationId())
                .processedAt(Instant.now())
                .build();
    }

    /**
     * Returns safe operational health, configuration posture, multi-provider failover readiness,
     * and bounded-cardinality metrics without sending any email or exposing credentials.
     */
    public Map<String, Object> getDeliveryOperationalHealth() {
        boolean secondaryConfigured = secondaryProviderAdapter != null
                || StringUtils.hasText(emailProperties.getSecondaryProviderId());
        Map<String, Object> failoverPosture = new LinkedHashMap<>();
        failoverPosture.put("failoverEnabled", emailProperties.isFailoverEnabled());
        failoverPosture.put("primaryProviderId", providerAdapter.getProviderId());
        failoverPosture.put("secondaryProviderId", secondaryProviderAdapter != null
                ? secondaryProviderAdapter.getProviderId()
                : (StringUtils.hasText(emailProperties.getSecondaryProviderId())
                ? emailProperties.getSecondaryProviderId() : "NONE"));
        failoverPosture.put("multiProviderFailoverStatus", secondaryConfigured
                ? "CONFIGURED"
                : "BLOCKED_SECONDARY_PROVIDER_NOT_CONFIGURED");

        Map<String, Object> health = new LinkedHashMap<>();
        health.put("service", "hyrrapp-notification-service.email-delivery");
        health.put("liveness", "UP");
        health.put("providerReadiness", providerAdapter.getProviderCapabilitiesAndReadiness());
        health.put("multiProviderFailover", failoverPosture);
        health.put("senderIdentity", Map.of(
                "defaultFromAddress", emailProperties.getFrom(),
                "defaultFromName", emailProperties.getFromName(),
                "defaultReplyTo", emailProperties.getReplyTo(),
                "verifiedDomain", emailProperties.getVerifiedDomain(),
                "approvedSenderCount", emailProperties.getApprovedSenderAddresses() != null
                        ? emailProperties.getApprovedSenderAddresses().size() : 0,
                "enforceTestRecipientAllowlist", emailProperties.isEnforceTestRecipientAllowlist()
        ));
        health.put("metrics", getMetricsSnapshot());
        return health;
    }

    public Map<String, Long> getMetricsSnapshot() {
        Map<String, Long> m = new LinkedHashMap<>();
        m.put("submissionAttempts", metricSubmissionAttempts.get());
        m.put("providerAccepted", metricProviderAccepted.get());
        m.put("sandboxSimulated", metricSandboxSimulated.get());
        m.put("rejectedRequests", metricRejectedRequests.get());
        m.put("suppressedRequests", metricSuppressedRequests.get());
        m.put("retryableFailures", metricRetryableFailures.get());
        m.put("permanentFailures", metricPermanentFailures.get());
        m.put("unknownOutcomes", metricUnknownOutcomes.get());
        m.put("rateLimited", metricRateLimited.get());
        m.put("failoverAttempts", metricFailoverAttempts.get());
        m.put("failoverSuccesses", metricFailoverSuccesses.get());
        m.put("recoveryAttempts", metricRecoveryAttempts.get());
        m.put("webhookProcessed", suppressionAndRecoveryService.getMetricWebhookProcessed());
        m.put("webhookDeduplicated", suppressionAndRecoveryService.getMetricWebhookDeduplicated());
        m.put("webhookOutOfOrderIgnored", suppressionAndRecoveryService.getMetricWebhookOutOfOrderIgnored());
        m.put("webhookRejectedSignatureOrReplay", suppressionAndRecoveryService.getMetricWebhookRejectedSignatureOrReplay());
        m.put("hardBouncesRecorded", suppressionAndRecoveryService.getMetricHardBouncesRecorded());
        m.put("softBouncesRecorded", suppressionAndRecoveryService.getMetricSoftBouncesRecorded());
        m.put("complaintsRecorded", suppressionAndRecoveryService.getMetricComplaintsRecorded());
        m.put("suppressionBlocks", suppressionAndRecoveryService.getMetricSuppressionBlocks());
        m.put("manualUnsuppressions", suppressionAndRecoveryService.getMetricManualUnsuppressions());
        m.put("totalLatencyMs", metricTotalLatencyMs.get());
        return m;
    }

    private NotificationDeliveryRecord persistSuppressedDeliveryRecord(
            EmailDeliveryRequest request,
            String normRecipient,
            String resolvedFrom,
            String idempKey,
            String payloadSha256,
            SuppressionEvaluationResult suppressionEval) {

        Optional<NotificationDeliveryRecord> existingOpt = deliveryRecordRepository.findByIdempotencyKey(idempKey);
        if (existingOpt.isPresent()) {
            return existingOpt.get();
        }
        LocalDateTime now = LocalDateTime.now();
        NotificationDeliveryRecord suppressed = NotificationDeliveryRecord.builder()
                .notificationId(request.getNotificationId())
                .tenantId(request.getTenantId())
                .userId(request.getUserId())
                .recipientEmail(normRecipient)
                .senderIdentity(resolvedFrom)
                .channel(NotificationChannel.EMAIL)
                .status(NotificationDeliveryRecord.DeliveryStatus.SUPPRESSED)
                .submissionState(EmailSubmissionState.SUPPRESSED.name())
                .providerId("SUPPRESSION_GATE")
                .errorCode(suppressionEval.getErrorCode().name())
                .templateId(request.getTemplateId())
                .templateVersion(request.getTemplateVersion())
                .correlationId(request.getCorrelationId())
                .payloadSha256(payloadSha256)
                .subject(request.getSubject())
                .emailType(StringUtils.hasText(request.getEmailType()) ? request.getEmailType() : "TRANSACTIONAL")
                .idempotencyKey(idempKey)
                .attemptCount(0)
                .failureReason(suppressionEval.getDiagnosticMessage())
                .failedAt(now)
                .build();
        return deliveryRecordRepository.save(suppressed);
    }

    private static class ValidationOutcome {
        final boolean valid;
        final EmailDeliveryErrorCode errorCode;
        final String diagnosticMessage;

        ValidationOutcome(boolean valid, EmailDeliveryErrorCode errorCode, String diagnosticMessage) {
            this.valid = valid;
            this.errorCode = errorCode;
            this.diagnosticMessage = diagnosticMessage;
        }
    }

    private ValidationOutcome validateRequest(EmailDeliveryRequest request) {
        if (request == null) {
            return new ValidationOutcome(false, EmailDeliveryErrorCode.INVALID_REQUEST, "EmailDeliveryRequest cannot be null");
        }

        // Security rule: reject any client-supplied flag attempting to disable sandbox restrictions
        if (Boolean.TRUE.equals(request.getClientOverrideDisableSandboxRestrictions())) {
            return new ValidationOutcome(false, EmailDeliveryErrorCode.CLIENT_TEST_MODE_OVERRIDE_REJECTED,
                    "Client-supplied flag to bypass sandbox/test-recipient restrictions is prohibited");
        }

        // Recipient validation
        String recipient = request.getRecipientEmail();
        if (!StringUtils.hasText(recipient)) {
            return new ValidationOutcome(false, EmailDeliveryErrorCode.INVALID_RECIPIENT, "Recipient email is required");
        }
        if (HEADER_INJECTION_PATTERN.matcher(recipient).find()) {
            return new ValidationOutcome(false, EmailDeliveryErrorCode.HEADER_INJECTION_DETECTED,
                    "CR/LF or control characters detected in recipientEmail");
        }
        String trimmedRecipient = recipient.trim();
        if (trimmedRecipient.contains(",") || trimmedRecipient.contains(";") || trimmedRecipient.length() > 254) {
            return new ValidationOutcome(false, EmailDeliveryErrorCode.INVALID_RECIPIENT,
                    "Single valid recipient address is required; bulk recipient lists are prohibited");
        }
        try {
            InternetAddress addr = new InternetAddress(trimmedRecipient, true);
            addr.validate();
            if (!trimmedRecipient.contains("@") || trimmedRecipient.endsWith("@") || trimmedRecipient.startsWith("@")) {
                return new ValidationOutcome(false, EmailDeliveryErrorCode.INVALID_RECIPIENT, "Malformed recipient email address");
            }
        } catch (AddressException ex) {
            return new ValidationOutcome(false, EmailDeliveryErrorCode.INVALID_RECIPIENT,
                    "Invalid recipient email syntax: " + ex.getMessage());
        }

        // Non-production test-recipient allowlist enforcement when configured
        if (emailProperties.isEnforceTestRecipientAllowlist()) {
            boolean allowed = emailProperties.getAllowedTestRecipients() != null
                    && emailProperties.getAllowedTestRecipients().stream()
                    .filter(StringUtils::hasText)
                    .anyMatch(r -> r.trim().equalsIgnoreCase(trimmedRecipient));
            if (!allowed) {
                return new ValidationOutcome(false, EmailDeliveryErrorCode.SANDBOX_RECIPIENT_RESTRICTED,
                        "Recipient is not in the approved non-production test recipient allowlist");
            }
        }

        // Sender validation
        if (!senderVerifier.isSenderAuthorized(request.getRequestedFromAddress())) {
            return new ValidationOutcome(false, EmailDeliveryErrorCode.UNAUTHORIZED_SENDER,
                    "Requested From sender identity is not in the approved platform sender allowlist");
        }
        if (StringUtils.hasText(request.getRequestedFromName())
                && HEADER_INJECTION_PATTERN.matcher(request.getRequestedFromName()).find()) {
            return new ValidationOutcome(false, EmailDeliveryErrorCode.HEADER_INJECTION_DETECTED,
                    "CR/LF or control characters detected in requestedFromName");
        }
        if (StringUtils.hasText(request.getRequestedReplyToAddress())
                && HEADER_INJECTION_PATTERN.matcher(request.getRequestedReplyToAddress()).find()) {
            return new ValidationOutcome(false, EmailDeliveryErrorCode.HEADER_INJECTION_DETECTED,
                    "CR/LF or control characters detected in requestedReplyToAddress");
        }

        // Subject & Content validation
        if (!StringUtils.hasText(request.getSubject())
                || !StringUtils.hasText(request.getHtmlBody())
                || !StringUtils.hasText(request.getPlainTextBody())) {
            return new ValidationOutcome(false, EmailDeliveryErrorCode.INVALID_REQUEST,
                    "Subject, htmlBody, and plainTextBody are all required");
        }
        if (HEADER_INJECTION_PATTERN.matcher(request.getSubject()).find()) {
            return new ValidationOutcome(false, EmailDeliveryErrorCode.HEADER_INJECTION_DETECTED,
                    "CR/LF or control characters detected in email subject");
        }
        if (request.getSubject().length() > emailProperties.getMaxSubjectLength()) {
            return new ValidationOutcome(false, EmailDeliveryErrorCode.CONTENT_SIZE_EXCEEDED,
                    "Subject exceeds maximum length of " + emailProperties.getMaxSubjectLength() + " characters");
        }
        if (request.getHtmlBody().getBytes(StandardCharsets.UTF_8).length > emailProperties.getMaxHtmlBodyBytes()
                || request.getPlainTextBody().getBytes(StandardCharsets.UTF_8).length > emailProperties.getMaxPlainTextBodyBytes()) {
            return new ValidationOutcome(false, EmailDeliveryErrorCode.CONTENT_SIZE_EXCEEDED,
                    "Email HTML or plain-text body exceeds configured byte size limit");
        }
        if (UNRESOLVED_PLACEHOLDER_PATTERN.matcher(request.getSubject()).find()
                || UNRESOLVED_PLACEHOLDER_PATTERN.matcher(request.getHtmlBody()).find()
                || UNRESOLVED_PLACEHOLDER_PATTERN.matcher(request.getPlainTextBody()).find()) {
            return new ValidationOutcome(false, EmailDeliveryErrorCode.UNRESOLVED_PLACEHOLDER_DETECTED,
                    "Unresolved template placeholder ({{...}}) detected in delivery request");
        }

        // Custom header validation
        if (request.getCustomHeaders() != null) {
            for (Map.Entry<String, String> entry : request.getCustomHeaders().entrySet()) {
                String k = entry.getKey();
                String v = entry.getValue();
                if (k != null && HEADER_INJECTION_PATTERN.matcher(k).find()) {
                    return new ValidationOutcome(false, EmailDeliveryErrorCode.HEADER_INJECTION_DETECTED,
                            "Header injection detected in custom header name");
                }
                if (v != null && HEADER_INJECTION_PATTERN.matcher(v).find()) {
                    return new ValidationOutcome(false, EmailDeliveryErrorCode.HEADER_INJECTION_DETECTED,
                            "Header injection detected in custom header value");
                }
            }
        }

        return new ValidationOutcome(true, EmailDeliveryErrorCode.NONE, "Validated");
    }

    private static class ReservationOutcome {
        final NotificationDeliveryRecord reservedRecord;
        final EmailDeliveryResult immediateResult;

        ReservationOutcome(NotificationDeliveryRecord reservedRecord, EmailDeliveryResult immediateResult) {
            this.reservedRecord = reservedRecord;
            this.immediateResult = immediateResult;
        }
    }

    private ReservationOutcome reserveOrDeduplicate(
            EmailDeliveryRequest request,
            String normRecipient,
            String resolvedFrom,
            String idempKey,
            String payloadSha256) {

        Optional<NotificationDeliveryRecord> existingOpt = deliveryRecordRepository.findByIdempotencyKey(idempKey);
        if (existingOpt.isPresent()) {
            NotificationDeliveryRecord existing = existingOpt.get();

            // Detect payload mismatch on same idempotencyKey
            if (StringUtils.hasText(existing.getPayloadSha256())
                    && !existing.getPayloadSha256().equals(payloadSha256)) {
                metricRejectedRequests.incrementAndGet();
                EmailDeliveryResult conflict = EmailDeliveryResult.builder()
                        .deliveryRecordId(existing.getId())
                        .notificationId(existing.getNotificationId())
                        .tenantId(existing.getTenantId())
                        .idempotencyKey(idempKey)
                        .deduplicated(false)
                        .providerId(existing.getProviderId())
                        .submissionState(EmailSubmissionState.REJECTED)
                        .legacyStatus(existing.getStatus())
                        .errorCode(EmailDeliveryErrorCode.PAYLOAD_MISMATCH_IDEMPOTENCY_CONFLICT)
                        .sanitizedDiagnosticMessage("Idempotency key '" + idempKey + "' was already used with a different recipient or message payload")
                        .safelyRetryable(false)
                        .attemptCount(existing.getAttemptCount())
                        .senderIdentityUsed(existing.getSenderIdentity())
                        .maskedRecipient(maskEmail(existing.getRecipientEmail()))
                        .processedAt(Instant.now())
                        .build();
                return new ReservationOutcome(null, conflict);
            }

            EmailSubmissionState existingSubState = parseSubmissionState(existing.getSubmissionState(), existing.getStatus());

            // Never blindly resend ACCEPTED, SIMULATED_SANDBOX, CONFIRMED_DELIVERED, HARD_BOUNCED, COMPLAINED, or UNKNOWN_OUTCOME!
            if (existingSubState == EmailSubmissionState.ACCEPTED
                    || existingSubState == EmailSubmissionState.SIMULATED_SANDBOX
                    || existingSubState == EmailSubmissionState.CONFIRMED_DELIVERED
                    || existingSubState == EmailSubmissionState.HARD_BOUNCED
                    || existingSubState == EmailSubmissionState.COMPLAINED
                    || existingSubState == EmailSubmissionState.UNKNOWN_OUTCOME) {
                EmailDeliveryResult dedupResult = EmailDeliveryResult.builder()
                        .deliveryRecordId(existing.getId())
                        .notificationId(existing.getNotificationId())
                        .tenantId(existing.getTenantId())
                        .idempotencyKey(idempKey)
                        .deduplicated(true)
                        .providerId(existing.getProviderId())
                        .providerMessageId(existing.getProviderMessageId())
                        .submissionState(existingSubState)
                        .legacyStatus(existing.getStatus())
                        .errorCode(parseErrorCode(existing.getErrorCode()))
                        .sanitizedDiagnosticMessage(existingSubState == EmailSubmissionState.UNKNOWN_OUTCOME
                                ? "Submission previously ended in UNKNOWN_OUTCOME; automatic duplicate resend is blocked pending reconciliation"
                                : "Duplicate delivery request safely deduplicated")
                        .safelyRetryable(false)
                        .attemptCount(existing.getAttemptCount())
                        .senderIdentityUsed(existing.getSenderIdentity())
                        .maskedRecipient(maskEmail(existing.getRecipientEmail()))
                        .templateId(existing.getTemplateId())
                        .templateVersion(existing.getTemplateVersion())
                        .correlationId(existing.getCorrelationId())
                        .processedAt(Instant.now())
                        .build();
                return new ReservationOutcome(null, dedupResult);
            }

            // Otherwise, increment attemptCount and mark SUBMISSION_IN_PROGRESS
            existing.setAttemptCount(existing.getAttemptCount() + 1);
            existing.setSubmissionState(EmailSubmissionState.SUBMISSION_IN_PROGRESS.name());
            existing.setLastAttemptAt(LocalDateTime.now());
            return new ReservationOutcome(deliveryRecordRepository.save(existing), null);
        }

        NotificationDeliveryRecord created = NotificationDeliveryRecord.builder()
                .notificationId(request.getNotificationId())
                .tenantId(request.getTenantId())
                .userId(request.getUserId())
                .recipientEmail(normRecipient)
                .senderIdentity(resolvedFrom)
                .channel(NotificationChannel.EMAIL)
                .status(NotificationDeliveryRecord.DeliveryStatus.QUEUED)
                .submissionState(EmailSubmissionState.SUBMISSION_IN_PROGRESS.name())
                .providerId(emailProperties.isEnabled() ? emailProperties.getProviderId() : "LOCAL_SANDBOX_CAPTURE")
                .errorCode(EmailDeliveryErrorCode.NONE.name())
                .templateId(request.getTemplateId())
                .templateVersion(request.getTemplateVersion())
                .correlationId(request.getCorrelationId())
                .payloadSha256(payloadSha256)
                .subject(request.getSubject())
                .emailType(StringUtils.hasText(request.getEmailType()) ? request.getEmailType() : "TRANSACTIONAL")
                .idempotencyKey(idempKey)
                .attemptCount(1)
                .lastAttemptAt(LocalDateTime.now())
                .build();

        return new ReservationOutcome(deliveryRecordRepository.save(created), null);
    }

    private NotificationDeliveryRecord finalizeDeliveryRecord(
            Long recordId,
            ProviderSubmissionResponse providerResponse) {

        NotificationDeliveryRecord record = deliveryRecordRepository.findById(recordId)
                .orElseThrow(() -> new IllegalStateException("Reserved delivery record " + recordId + " missing"));

        LocalDateTime now = LocalDateTime.now();
        record.setProviderId(providerResponse.getProviderId());
        record.setProviderMessageId(providerResponse.getProviderMessageId());
        record.setSubmissionState(providerResponse.getSubmissionState().name());
        record.setErrorCode(providerResponse.getErrorCode().name());
        record.setLastAttemptAt(now);

        switch (providerResponse.getSubmissionState()) {
            case ACCEPTED, SIMULATED_SANDBOX -> {
                // Use SENT for provider acceptance (never conflating submission with CONFIRMED_DELIVERED)
                record.setStatus(NotificationDeliveryRecord.DeliveryStatus.SENT);
                record.setSubmittedAt(now);
                record.setFailureReason(null);
            }
            case CONFIRMED_DELIVERED -> {
                record.setStatus(NotificationDeliveryRecord.DeliveryStatus.DELIVERED);
                record.setSubmittedAt(now);
                record.setDeliveredAt(now);
                record.setFailureReason(null);
            }
            case UNKNOWN_OUTCOME -> {
                record.setStatus(NotificationDeliveryRecord.DeliveryStatus.SENT);
                record.setFailureReason(providerResponse.getSanitizedDiagnosticMessage());
            }
            default -> {
                record.setStatus(NotificationDeliveryRecord.DeliveryStatus.FAILED);
                record.setFailedAt(now);
                record.setFailureReason(providerResponse.getSanitizedDiagnosticMessage());
            }
        }

        return deliveryRecordRepository.save(record);
    }

    private EmailDeliveryResult recordRejectedSubmission(
            EmailDeliveryRequest request,
            EmailDeliveryErrorCode errorCode,
            String diagnosticMessage) {

        String recipient = request != null && request.getRecipientEmail() != null
                ? request.getRecipientEmail() : "invalid";
        return EmailDeliveryResult.builder()
                .notificationId(request != null ? request.getNotificationId() : null)
                .tenantId(request != null ? request.getTenantId() : null)
                .idempotencyKey(request != null ? request.getIdempotencyKey() : null)
                .deduplicated(false)
                .providerId("VALIDATION_GATE")
                .submissionState(EmailSubmissionState.REJECTED)
                .legacyStatus(NotificationDeliveryRecord.DeliveryStatus.FAILED)
                .errorCode(errorCode)
                .sanitizedDiagnosticMessage(diagnosticMessage)
                .safelyRetryable(false)
                .attemptCount(0)
                .maskedRecipient(maskEmail(recipient))
                .templateId(request != null ? request.getTemplateId() : null)
                .templateVersion(request != null ? request.getTemplateVersion() : null)
                .correlationId(request != null ? request.getCorrelationId() : null)
                .latencyMs(0L)
                .processedAt(Instant.now())
                .build();
    }

    private EmailDeliveryResult toDeliveryResult(
            NotificationDeliveryRecord record,
            ProviderSubmissionResponse providerResponse,
            boolean deduplicated) {

        return EmailDeliveryResult.builder()
                .deliveryRecordId(record.getId())
                .notificationId(record.getNotificationId())
                .tenantId(record.getTenantId())
                .idempotencyKey(record.getIdempotencyKey())
                .deduplicated(deduplicated)
                .providerId(record.getProviderId())
                .providerMessageId(record.getProviderMessageId())
                .submissionState(providerResponse.getSubmissionState())
                .legacyStatus(record.getStatus())
                .errorCode(providerResponse.getErrorCode())
                .sanitizedDiagnosticMessage(providerResponse.getSanitizedDiagnosticMessage())
                .safelyRetryable(providerResponse.isSafelyRetryable())
                .retryAfterSeconds(providerResponse.getRetryAfterSeconds())
                .attemptCount(record.getAttemptCount())
                .senderIdentityUsed(record.getSenderIdentity())
                .maskedRecipient(maskEmail(record.getRecipientEmail()))
                .templateId(record.getTemplateId())
                .templateVersion(record.getTemplateVersion())
                .correlationId(record.getCorrelationId())
                .latencyMs(providerResponse.getLatencyMs())
                .processedAt(Instant.now())
                .build();
    }

    private void updateMetricsForProviderResponse(ProviderSubmissionResponse resp) {
        metricTotalLatencyMs.addAndGet(Math.max(0L, resp.getLatencyMs()));
        switch (resp.getSubmissionState()) {
            case ACCEPTED, CONFIRMED_DELIVERED -> metricProviderAccepted.incrementAndGet();
            case SIMULATED_SANDBOX -> metricSandboxSimulated.incrementAndGet();
            case RETRYABLE_FAILURE -> {
                metricRetryableFailures.incrementAndGet();
                if (resp.getErrorCode() == EmailDeliveryErrorCode.PROVIDER_RATE_LIMITED) {
                    metricRateLimited.incrementAndGet();
                }
            }
            case PERMANENT_FAILURE -> metricPermanentFailures.incrementAndGet();
            case UNKNOWN_OUTCOME -> metricUnknownOutcomes.incrementAndGet();
            default -> {
            }
        }
    }

    private EmailSubmissionState parseSubmissionState(String raw, NotificationDeliveryRecord.DeliveryStatus fallback) {
        if (StringUtils.hasText(raw)) {
            try {
                return EmailSubmissionState.valueOf(raw.trim());
            } catch (IllegalArgumentException ignored) {
            }
        }
        if (fallback == null) return EmailSubmissionState.REQUEST_RECEIVED;
        return switch (fallback) {
            case QUEUED -> EmailSubmissionState.REQUEST_RECEIVED;
            case SENT -> EmailSubmissionState.ACCEPTED;
            case DELIVERED -> EmailSubmissionState.CONFIRMED_DELIVERED;
            case FAILED -> EmailSubmissionState.PERMANENT_FAILURE;
            case SUPPRESSED -> EmailSubmissionState.SUPPRESSED;
        };
    }

    private EmailDeliveryErrorCode parseErrorCode(String raw) {
        if (StringUtils.hasText(raw)) {
            try {
                return EmailDeliveryErrorCode.valueOf(raw.trim());
            } catch (IllegalArgumentException ignored) {
            }
        }
        return EmailDeliveryErrorCode.NONE;
    }

    private String computePayloadSha256(String recipient, String subject, String htmlBody) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            String canonical = (recipient != null ? recipient : "")
                    + "|" + (subject != null ? subject : "")
                    + "|" + (htmlBody != null ? htmlBody : "");
            byte[] hash = digest.digest(canonical.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    public static String maskEmail(String email) {
        if (!StringUtils.hasText(email) || !email.contains("@")) {
            return "***";
        }
        String[] parts = email.trim().split("@", 2);
        String local = parts[0];
        String domain = parts[1];
        if (local.length() <= 2) {
            return local.charAt(0) + "*@" + domain;
        }
        return local.charAt(0) + "***" + local.charAt(local.length() - 1) + "@" + domain;
    }
}
