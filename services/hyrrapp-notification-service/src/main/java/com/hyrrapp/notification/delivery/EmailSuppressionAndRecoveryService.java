package com.hyrrapp.notification.delivery;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.notification.config.NotificationEmailProperties;
import com.hyrrapp.notification.entity.EmailDeliveryWebhookEvent;
import com.hyrrapp.notification.entity.EmailDeliveryWebhookEvent.CanonicalDeliveryEventType;
import com.hyrrapp.notification.entity.EmailDeliveryWebhookEvent.WebhookProcessingOutcome;
import com.hyrrapp.notification.entity.EmailRecipientSuppression;
import com.hyrrapp.notification.entity.EmailRecipientSuppression.SuppressionReason;
import com.hyrrapp.notification.entity.EmailRecipientSuppression.SuppressionScope;
import com.hyrrapp.notification.entity.EmailRecipientSuppression.SuppressionStatus;
import com.hyrrapp.notification.entity.Notification;
import com.hyrrapp.notification.entity.NotificationDeliveryRecord;
import com.hyrrapp.notification.repository.EmailDeliveryWebhookEventRepository;
import com.hyrrapp.notification.repository.EmailRecipientSuppressionRepository;
import com.hyrrapp.notification.repository.NotificationDeliveryRecordRepository;
import com.hyrrapp.notification.repository.NotificationRepository;
import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator;
import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator.CommunicationPurpose;
import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator.ConsentDecision;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Module 22: Authoritative Bounce/Complaint Webhook Processor, Privacy-Safe Recipient
 * Suppression List Manager, and Bounded Delivery Recovery Service.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailSuppressionAndRecoveryService {

    private final NotificationEmailProperties emailProperties;
    private final EmailRecipientSuppressionRepository suppressionRepository;
    private final EmailDeliveryWebhookEventRepository webhookEventRepository;
    private final NotificationDeliveryRecordRepository deliveryRecordRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationConsentPolicyEvaluator consentPolicyEvaluator;

    // Operational counters (bounded cardinality, zero PII)
    private final AtomicLong metricWebhookProcessed = new AtomicLong();
    private final AtomicLong metricWebhookDeduplicated = new AtomicLong();
    private final AtomicLong metricWebhookOutOfOrderIgnored = new AtomicLong();
    private final AtomicLong metricWebhookRejectedSignatureOrReplay = new AtomicLong();
    private final AtomicLong metricHardBouncesRecorded = new AtomicLong();
    private final AtomicLong metricSoftBouncesRecorded = new AtomicLong();
    private final AtomicLong metricComplaintsRecorded = new AtomicLong();
    private final AtomicLong metricSuppressionBlocks = new AtomicLong();
    private final AtomicLong metricManualUnsuppressions = new AtomicLong();

    // Test hook to simulate suppression store outage for fail-closed verification
    private final AtomicBoolean simulateSuppressionStoreOutage = new AtomicBoolean(false);

    public void setSimulateSuppressionStoreOutage(boolean outage) {
        this.simulateSuppressionStoreOutage.set(outage);
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SuppressionEvaluationResult {
        private boolean suppressed;
        private EmailDeliveryErrorCode errorCode;
        private SuppressionReason reason;
        private SuppressionScope scope;
        private Long suppressionId;
        private String diagnosticMessage;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProviderWebhookPayload {
        private String providerId;
        private String providerEventId;
        private String providerMessageId;
        private Long deliveryRecordId;
        private String recipientEmail;
        private Long tenantId;
        private CanonicalDeliveryEventType eventType;
        /**
         * Optional sub-classification: NONEXISTENT_MAILBOX, INVALID_DOMAIN, MAILBOX_FULL,
         * PROVIDER_CONFIG_REJECTION, INVALID_PROVIDER_CREDENTIALS, ABUSE_COMPLAINT.
         */
        private String bounceSubType;
        private String diagnosticMessage;
        private Long eventTimestampEpochSeconds;
        private String correlationId;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class WebhookProcessingResult {
        private Long webhookEventRecordId;
        private String providerId;
        private String providerEventId;
        private String providerMessageId;
        private Long deliveryRecordId;
        private CanonicalDeliveryEventType eventType;
        private WebhookProcessingOutcome outcome;
        private EmailSubmissionState resultingSubmissionState;
        private boolean recipientSuppressed;
        private Long suppressionId;
        private String sanitizedDiagnostic;
        private Instant processedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UnsuppressRequest {
        private boolean confirmed;
        private String reason;
        private String actorId;
        private String actorRole;
        private Long callerTenantId;
        private String correlationId;
    }

    /**
     * Evaluates whether a recipient is actively suppressed for the given tenant and communication purpose.
     * Enforces fail-closed behavior for optional/non-essential emails if the suppression store is unavailable.
     */
    public SuppressionEvaluationResult evaluateSuppression(
            String recipientEmail,
            Long tenantId,
            String communicationPurposeOrEmailType) {

        if (!StringUtils.hasText(recipientEmail)) {
            return SuppressionEvaluationResult.builder()
                    .suppressed(false)
                    .errorCode(EmailDeliveryErrorCode.NONE)
                    .build();
        }

        String normalizedEmail = normalizeEmail(recipientEmail);
        String recipientHash = computeRecipientHmac(normalizedEmail);
        boolean isEssentialSecurity = "ESSENTIAL_SECURITY_AND_COMPLIANCE".equalsIgnoreCase(communicationPurposeOrEmailType)
                || "SECURITY".equalsIgnoreCase(communicationPurposeOrEmailType);

        List<EmailRecipientSuppression> activeSuppressions;
        try {
            if (simulateSuppressionStoreOutage.get()) {
                throw new IllegalStateException("Simulated suppression store database outage");
            }
            activeSuppressions = suppressionRepository.findByRecipientHashAndStatus(
                    recipientHash, SuppressionStatus.ACTIVE);
        } catch (Exception ex) {
            log.error("Suppression store unavailable while checking recipientHash={} [essential={}]: {}",
                    recipientHash.substring(0, 12), isEssentialSecurity, ex.getMessage());
            if (!isEssentialSecurity && emailProperties.isFailClosedOnSuppressionStoreOutageForOptional()) {
                metricSuppressionBlocks.incrementAndGet();
                return SuppressionEvaluationResult.builder()
                        .suppressed(true)
                        .errorCode(EmailDeliveryErrorCode.SUPPRESSION_STORE_UNAVAILABLE_FAIL_CLOSED)
                        .diagnosticMessage("Suppression store unavailable; failing closed for non-essential communication")
                        .build();
            }
            return SuppressionEvaluationResult.builder()
                    .suppressed(false)
                    .errorCode(EmailDeliveryErrorCode.NONE)
                    .diagnosticMessage("Suppression store unavailable; essential security communication allowed under controlled fallback")
                    .build();
        }

        for (EmailRecipientSuppression supp : activeSuppressions) {
            boolean matchesScope = switch (supp.getScopeType()) {
                case GLOBAL -> true;
                case TENANT -> supp.getTenantId() != null && supp.getTenantId().equals(tenantId);
                case PURPOSE -> {
                    boolean tenantMatch = supp.getTenantId() == null || supp.getTenantId().equals(tenantId);
                    boolean purposeMatch = StringUtils.hasText(supp.getCommunicationPurpose())
                            && supp.getCommunicationPurpose().equalsIgnoreCase(communicationPurposeOrEmailType);
                    yield tenantMatch && purposeMatch;
                }
            };

            if (matchesScope) {
                metricSuppressionBlocks.incrementAndGet();
                EmailDeliveryErrorCode errCode = mapReasonToErrorCode(supp.getReason());
                return SuppressionEvaluationResult.builder()
                        .suppressed(true)
                        .errorCode(errCode)
                        .reason(supp.getReason())
                        .scope(supp.getScopeType())
                        .suppressionId(supp.getId())
                        .diagnosticMessage("Recipient is actively suppressed [reason=" + supp.getReason()
                                + ", scope=" + supp.getScopeType() + "]")
                        .build();
            }
        }

        return SuppressionEvaluationResult.builder()
                .suppressed(false)
                .errorCode(EmailDeliveryErrorCode.NONE)
                .build();
    }

    /**
     * Processes an authenticated, timestamped, replay-protected provider delivery/bounce/complaint webhook.
     */
    @Transactional
    public WebhookProcessingResult processAuthenticatedWebhook(
            ProviderWebhookPayload payload,
            String signatureHeader,
            String timestampHeader,
            String eventIdHeader) {

        if (payload == null || payload.getEventType() == null) {
            metricWebhookRejectedSignatureOrReplay.incrementAndGet();
            throw new IllegalArgumentException("Webhook payload and eventType are required");
        }

        String providerId = StringUtils.hasText(payload.getProviderId())
                ? payload.getProviderId().trim()
                : emailProperties.getProviderId();
        String eventId = StringUtils.hasText(eventIdHeader)
                ? eventIdHeader.trim()
                : (StringUtils.hasText(payload.getProviderEventId()) ? payload.getProviderEventId().trim() : null);

        if (!StringUtils.hasText(eventId)) {
            metricWebhookRejectedSignatureOrReplay.incrementAndGet();
            throw new AccessDeniedException("Missing required webhook event ID (X-HirrApp-Webhook-Event-Id)");
        }

        // 1. Verify timestamp replay window BEFORE mutating state
        long eventEpochSeconds = parseAndValidateTimestamp(timestampHeader, payload.getEventTimestampEpochSeconds());

        // 2. Verify HMAC-SHA256 webhook signature BEFORE mutating state
        String expectedSignature = computeWebhookSignature(
                eventEpochSeconds,
                providerId,
                eventId,
                payload.getProviderMessageId(),
                payload.getEventType().name());

        if (!StringUtils.hasText(signatureHeader)
                || !MessageDigest.isEqual(
                expectedSignature.getBytes(StandardCharsets.UTF_8),
                signatureHeader.trim().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8))) {
            metricWebhookRejectedSignatureOrReplay.incrementAndGet();
            throw new AccessDeniedException("Invalid or unverified provider webhook HMAC signature");
        }

        // 3. Idempotent deduplication by (providerId, providerEventId)
        Optional<EmailDeliveryWebhookEvent> existingEvtOpt =
                webhookEventRepository.findByProviderIdAndProviderEventId(providerId, eventId);
        if (existingEvtOpt.isPresent()) {
            metricWebhookDeduplicated.incrementAndGet();
            EmailDeliveryWebhookEvent existingEvt = existingEvtOpt.get();
            EmailSubmissionState currentSubState = existingEvt.getDeliveryRecordId() != null
                    ? deliveryRecordRepository.findById(existingEvt.getDeliveryRecordId())
                    .map(r -> EmailSubmissionState.valueOf(r.getSubmissionState()))
                    .orElse(null)
                    : null;
            return WebhookProcessingResult.builder()
                    .webhookEventRecordId(existingEvt.getId())
                    .providerId(providerId)
                    .providerEventId(eventId)
                    .providerMessageId(existingEvt.getProviderMessageId())
                    .deliveryRecordId(existingEvt.getDeliveryRecordId())
                    .eventType(existingEvt.getEventType())
                    .outcome(WebhookProcessingOutcome.DEDUPLICATED)
                    .resultingSubmissionState(currentSubState)
                    .recipientSuppressed(false)
                    .sanitizedDiagnostic("Duplicate provider webhook event safely deduplicated")
                    .processedAt(Instant.now())
                    .build();
        }

        // 4. Correlate with NotificationDeliveryRecord
        Optional<NotificationDeliveryRecord> recordOpt = Optional.empty();
        if (payload.getDeliveryRecordId() != null) {
            recordOpt = deliveryRecordRepository.findById(payload.getDeliveryRecordId());
        }
        if (recordOpt.isEmpty() && StringUtils.hasText(payload.getProviderMessageId())) {
            recordOpt = deliveryRecordRepository.findByProviderMessageId(payload.getProviderMessageId().trim());
        }

        String sanitizedDiag = consentPolicyEvaluator.sanitizeSensitiveContent(
                StringUtils.hasText(payload.getDiagnosticMessage())
                        ? payload.getDiagnosticMessage()
                        : "Provider webhook event " + payload.getEventType());

        if (recordOpt.isEmpty()) {
            EmailDeliveryWebhookEvent unmatched = EmailDeliveryWebhookEvent.builder()
                    .providerId(providerId)
                    .providerEventId(eventId)
                    .providerMessageId(payload.getProviderMessageId())
                    .tenantId(payload.getTenantId())
                    .eventType(payload.getEventType())
                    .bounceClassification(payload.getBounceSubType())
                    .processingOutcome(WebhookProcessingOutcome.UNMATCHED_MESSAGE_ID)
                    .diagnosticSummary(sanitizedDiag)
                    .providerTimestamp(eventEpochSeconds)
                    .correlationId(payload.getCorrelationId())
                    .build();
            unmatched = webhookEventRepository.save(unmatched);
            return WebhookProcessingResult.builder()
                    .webhookEventRecordId(unmatched.getId())
                    .providerId(providerId)
                    .providerEventId(eventId)
                    .providerMessageId(payload.getProviderMessageId())
                    .eventType(payload.getEventType())
                    .outcome(WebhookProcessingOutcome.UNMATCHED_MESSAGE_ID)
                    .recipientSuppressed(false)
                    .sanitizedDiagnostic("Webhook recorded as UNMATCHED_MESSAGE_ID; no matching delivery record found")
                    .processedAt(Instant.now())
                    .build();
        }

        NotificationDeliveryRecord record = recordOpt.get();
        EmailSubmissionState currentState = parseCurrentState(record);
        EmailSubmissionState targetState = mapWebhookEventToSubmissionState(payload.getEventType());

        // 5. Enforce Monotonic State Transition Integrity (Out-of-order protection)
        if (!currentState.canTransitionViaWebhookTo(targetState)) {
            metricWebhookOutOfOrderIgnored.incrementAndGet();
            EmailDeliveryWebhookEvent outOfOrderEvt = EmailDeliveryWebhookEvent.builder()
                    .providerId(providerId)
                    .providerEventId(eventId)
                    .providerMessageId(record.getProviderMessageId())
                    .deliveryRecordId(record.getId())
                    .tenantId(record.getTenantId())
                    .eventType(payload.getEventType())
                    .bounceClassification(payload.getBounceSubType())
                    .processingOutcome(WebhookProcessingOutcome.IGNORED_OUT_OF_ORDER)
                    .diagnosticSummary("Out-of-order webhook " + payload.getEventType()
                            + " ignored because delivery record is already in " + currentState)
                    .providerTimestamp(eventEpochSeconds)
                    .correlationId(payload.getCorrelationId())
                    .build();
            outOfOrderEvt = webhookEventRepository.save(outOfOrderEvt);
            return WebhookProcessingResult.builder()
                    .webhookEventRecordId(outOfOrderEvt.getId())
                    .providerId(providerId)
                    .providerEventId(eventId)
                    .providerMessageId(record.getProviderMessageId())
                    .deliveryRecordId(record.getId())
                    .eventType(payload.getEventType())
                    .outcome(WebhookProcessingOutcome.IGNORED_OUT_OF_ORDER)
                    .resultingSubmissionState(currentState)
                    .recipientSuppressed(false)
                    .sanitizedDiagnostic(outOfOrderEvt.getDiagnosticSummary())
                    .processedAt(Instant.now())
                    .build();
        }

        // 6. Apply state transition and evaluate bounce/complaint suppression rules
        LocalDateTime now = LocalDateTime.now();
        record.setSubmissionState(targetState.name());
        boolean suppressedNow = false;
        Long suppressionId = null;
        String recipientEmail = StringUtils.hasText(record.getRecipientEmail())
                ? record.getRecipientEmail()
                : payload.getRecipientEmail();

        switch (payload.getEventType()) {
            case ACCEPTED -> {
                record.setStatus(NotificationDeliveryRecord.DeliveryStatus.SENT);
                if (record.getSubmittedAt() == null) {
                    record.setSubmittedAt(now);
                }
            }
            case DELIVERED -> {
                record.setStatus(NotificationDeliveryRecord.DeliveryStatus.DELIVERED);
                record.setDeliveredAt(now);
                record.setErrorCode(EmailDeliveryErrorCode.NONE.name());
                record.setFailureReason(null);
            }
            case DEFERRED -> {
                record.setStatus(NotificationDeliveryRecord.DeliveryStatus.SENT);
                record.setFailureReason(sanitizedDiag);
            }
            case SOFT_BOUNCE -> {
                metricSoftBouncesRecorded.incrementAndGet();
                record.setStatus(NotificationDeliveryRecord.DeliveryStatus.FAILED);
                record.setFailedAt(now);
                record.setFailureReason(sanitizedDiag);
                if (StringUtils.hasText(recipientEmail)) {
                    EmailRecipientSuppression softSupp = recordSoftBounceAndMaybeSuppress(
                            recipientEmail,
                            record.getTenantId(),
                            providerId,
                            eventId,
                            payload.getBounceSubType(),
                            payload.getCorrelationId());
                    if (softSupp != null && softSupp.getStatus() == SuppressionStatus.ACTIVE) {
                        suppressedNow = true;
                        suppressionId = softSupp.getId();
                        record.setErrorCode(EmailDeliveryErrorCode.RECIPIENT_SUPPRESSED_SOFT_BOUNCE_THRESHOLD.name());
                    }
                }
            }
            case HARD_BOUNCE -> {
                // Distinguish true recipient hard bounce from provider configuration rejection!
                if (isProviderConfigRejection(payload.getBounceSubType())) {
                    record.setSubmissionState(EmailSubmissionState.PERMANENT_FAILURE.name());
                    record.setStatus(NotificationDeliveryRecord.DeliveryStatus.FAILED);
                    record.setErrorCode(EmailDeliveryErrorCode.INVALID_PROVIDER_CREDENTIALS.name());
                    record.setFailedAt(now);
                    record.setFailureReason("Provider configuration/authentication rejection (recipient NOT suppressed): " + sanitizedDiag);
                    targetState = EmailSubmissionState.PERMANENT_FAILURE;
                } else {
                    metricHardBouncesRecorded.incrementAndGet();
                    record.setStatus(NotificationDeliveryRecord.DeliveryStatus.FAILED);
                    record.setErrorCode(EmailDeliveryErrorCode.RECIPIENT_SUPPRESSED_HARD_BOUNCE.name());
                    record.setFailedAt(now);
                    record.setFailureReason(sanitizedDiag);
                    if (StringUtils.hasText(recipientEmail)) {
                        EmailRecipientSuppression hardSupp = createOrActivateSuppression(
                                recipientEmail,
                                SuppressionScope.GLOBAL,
                                record.getTenantId(),
                                null,
                                SuppressionReason.HARD_BOUNCE,
                                StringUtils.hasText(payload.getBounceSubType()) ? payload.getBounceSubType() : "NONEXISTENT_MAILBOX",
                                providerId,
                                eventId,
                                "WEBHOOK:" + providerId,
                                payload.getCorrelationId());
                        suppressedNow = true;
                        suppressionId = hardSupp.getId();
                    }
                }
            }
            case COMPLAINT -> {
                metricComplaintsRecorded.incrementAndGet();
                record.setStatus(NotificationDeliveryRecord.DeliveryStatus.SUPPRESSED);
                record.setErrorCode(EmailDeliveryErrorCode.RECIPIENT_SUPPRESSED_COMPLAINT.name());
                record.setFailedAt(now);
                record.setFailureReason(sanitizedDiag);
                if (StringUtils.hasText(recipientEmail)) {
                    EmailRecipientSuppression complaintSupp = createOrActivateSuppression(
                            recipientEmail,
                            SuppressionScope.GLOBAL,
                            record.getTenantId(),
                            null,
                            SuppressionReason.SPAM_COMPLAINT,
                            "ABUSE_COMPLAINT",
                            providerId,
                            eventId,
                            "WEBHOOK:" + providerId,
                            payload.getCorrelationId());
                    suppressedNow = true;
                    suppressionId = complaintSupp.getId();
                }
            }
            case REJECTED -> {
                // Provider-level rejection (e.g. unverified sender or provider config error) never suppresses recipient
                record.setStatus(NotificationDeliveryRecord.DeliveryStatus.FAILED);
                record.setSubmissionState(EmailSubmissionState.PERMANENT_FAILURE.name());
                record.setErrorCode(EmailDeliveryErrorCode.PERMANENT_PROVIDER_REJECTION.name());
                record.setFailedAt(now);
                record.setFailureReason(sanitizedDiag);
                targetState = EmailSubmissionState.PERMANENT_FAILURE;
            }
        }

        deliveryRecordRepository.save(record);

        EmailDeliveryWebhookEvent processedEvt = EmailDeliveryWebhookEvent.builder()
                .providerId(providerId)
                .providerEventId(eventId)
                .providerMessageId(record.getProviderMessageId())
                .deliveryRecordId(record.getId())
                .tenantId(record.getTenantId())
                .eventType(payload.getEventType())
                .bounceClassification(payload.getBounceSubType())
                .processingOutcome(WebhookProcessingOutcome.PROCESSED)
                .diagnosticSummary(sanitizedDiag)
                .providerTimestamp(eventEpochSeconds)
                .correlationId(payload.getCorrelationId())
                .build();
        processedEvt = webhookEventRepository.save(processedEvt);
        metricWebhookProcessed.incrementAndGet();

        return WebhookProcessingResult.builder()
                .webhookEventRecordId(processedEvt.getId())
                .providerId(providerId)
                .providerEventId(eventId)
                .providerMessageId(record.getProviderMessageId())
                .deliveryRecordId(record.getId())
                .eventType(payload.getEventType())
                .outcome(WebhookProcessingOutcome.PROCESSED)
                .resultingSubmissionState(targetState)
                .recipientSuppressed(suppressedNow)
                .suppressionId(suppressionId)
                .sanitizedDiagnostic(sanitizedDiag)
                .processedAt(Instant.now())
                .build();
    }

    /**
     * Creates or updates an active recipient suppression record using keyed HMAC-SHA256 + masked email.
     */
    @Transactional
    public EmailRecipientSuppression createOrActivateSuppression(
            String recipientEmail,
            SuppressionScope scopeType,
            Long tenantId,
            String communicationPurpose,
            SuppressionReason reason,
            String bounceCategory,
            String providerId,
            String sourceEventId,
            String createdBy,
            String correlationId) {

        String normalizedEmail = normalizeEmail(recipientEmail);
        String recipientHash = computeRecipientHmac(normalizedEmail);
        String masked = EmailDeliveryService.maskEmail(normalizedEmail);
        SuppressionScope effectiveScope = scopeType != null ? scopeType : SuppressionScope.GLOBAL;

        List<EmailRecipientSuppression> existingActive = suppressionRepository.findByRecipientHashAndStatus(
                recipientHash, SuppressionStatus.ACTIVE);
        for (EmailRecipientSuppression existing : existingActive) {
            if (existing.getScopeType() == effectiveScope
                    && ((existing.getTenantId() == null && tenantId == null)
                    || (existing.getTenantId() != null && existing.getTenantId().equals(tenantId)))) {
                existing.setReason(reason);
                existing.setBounceCategory(bounceCategory);
                existing.setProviderId(providerId);
                existing.setSourceEventId(sourceEventId);
                return suppressionRepository.save(existing);
            }
        }

        EmailRecipientSuppression created = EmailRecipientSuppression.builder()
                .recipientHash(recipientHash)
                .maskedRecipient(masked)
                .scopeType(effectiveScope)
                .tenantId(tenantId)
                .communicationPurpose(communicationPurpose)
                .reason(reason)
                .bounceCategory(bounceCategory)
                .status(SuppressionStatus.ACTIVE)
                .providerId(providerId)
                .sourceEventId(sourceEventId)
                .softBounceCount(reason == SuppressionReason.SOFT_BOUNCE_THRESHOLD_EXCEEDED
                        ? emailProperties.getSoftBounceSuppressionThreshold() : 0)
                .createdBy(createdBy)
                .correlationId(correlationId)
                .build();
        return suppressionRepository.save(created);
    }

    /**
     * Controlled Super Admin unsuppression workflow.
     * Hard-bounce and spam-complaint suppressions never expire automatically; unsuppression
     * requires explicit confirmation, a non-empty reason, and preserves original suppression metadata.
     */
    @Transactional
    public EmailRecipientSuppression unsuppressRecipient(Long suppressionId, UnsuppressRequest request) {
        if (request == null || !request.isConfirmed()) {
            throw new IllegalArgumentException("Explicit confirmation (confirmed=true) is required to unsuppress a recipient");
        }
        if (!StringUtils.hasText(request.getReason()) || request.getReason().trim().length() < 5) {
            throw new IllegalArgumentException("A non-empty audit reason (at least 5 characters) is required for unsuppression");
        }
        if (!StringUtils.hasText(request.getActorId())) {
            throw new AccessDeniedException("Authenticated administrator actorId is required for unsuppression");
        }

        EmailRecipientSuppression suppression = suppressionRepository.findById(suppressionId)
                .orElseThrow(() -> new ResourceNotFoundException("EmailRecipientSuppression", "id", suppressionId));

        if (request.getCallerTenantId() != null && suppression.getTenantId() != null
                && !request.getCallerTenantId().equals(suppression.getTenantId())) {
            throw new AccessDeniedException("Cross-tenant unsuppression is denied");
        }

        suppression.setStatus(SuppressionStatus.UNSUPPRESSED);
        suppression.setUnsuppressedBy(request.getActorId().trim());
        suppression.setUnsuppressedReason(request.getReason().trim());
        suppression.setUnsuppressedAt(LocalDateTime.now());
        metricManualUnsuppressions.incrementAndGet();

        log.info("Audit: Recipient suppression id={} [masked={}, originalReason={}] unsuppressed by actor={} [reason={}]",
                suppression.getId(), suppression.getMaskedRecipient(), suppression.getReason(),
                suppression.getUnsuppressedBy(), suppression.getUnsuppressedReason());

        return suppressionRepository.save(suppression);
    }

    /**
     * Pre-retry eligibility verification for a failed/retryable delivery record.
     * Re-evaluates:
     * 1. Ambiguous outcome protection (never auto-retry UNKNOWN_OUTCOME)
     * 2. Terminal state & max retry limit
     * 3. Active recipient suppression list (closing race window if suppression arrived while queued)
     * 4. Module 15 recipient consent (closing race window if user withdrew consent while queued)
     */
    @Transactional
    public SuppressionEvaluationResult verifyAndPrepareForRetry(NotificationDeliveryRecord record) {
        EmailSubmissionState currentState = parseCurrentState(record);

        if (currentState == EmailSubmissionState.UNKNOWN_OUTCOME) {
            return SuppressionEvaluationResult.builder()
                    .suppressed(true)
                    .errorCode(EmailDeliveryErrorCode.AMBIGUOUS_OUTCOME_RETRY_BLOCKED)
                    .diagnosticMessage("Automatic retry blocked because previous submission ended in UNKNOWN_OUTCOME")
                    .build();
        }

        if (currentState.isTerminalWithoutReconciliation()) {
            return SuppressionEvaluationResult.builder()
                    .suppressed(true)
                    .errorCode(EmailDeliveryErrorCode.PERMANENT_PROVIDER_REJECTION)
                    .diagnosticMessage("Delivery record is already in terminal state " + currentState)
                    .build();
        }

        if (record.getAttemptCount() >= emailProperties.getMaxRetries()) {
            record.setSubmissionState(EmailSubmissionState.PERMANENT_FAILURE.name());
            record.setStatus(NotificationDeliveryRecord.DeliveryStatus.FAILED);
            record.setErrorCode(EmailDeliveryErrorCode.MAX_RETRIES_EXHAUSTED.name());
            record.setFailedAt(LocalDateTime.now());
            record.setFailureReason("Maximum bounded retry attempts (" + emailProperties.getMaxRetries() + ") reached");
            deliveryRecordRepository.save(record);
            return SuppressionEvaluationResult.builder()
                    .suppressed(true)
                    .errorCode(EmailDeliveryErrorCode.MAX_RETRIES_EXHAUSTED)
                    .diagnosticMessage(record.getFailureReason())
                    .build();
        }

        // Re-check recipient suppression list before retry
        SuppressionEvaluationResult suppEval = evaluateSuppression(
                record.getRecipientEmail(),
                record.getTenantId(),
                record.getEmailType());
        if (suppEval.isSuppressed()) {
            record.setSubmissionState(EmailSubmissionState.SUPPRESSED.name());
            record.setStatus(NotificationDeliveryRecord.DeliveryStatus.SUPPRESSED);
            record.setErrorCode(suppEval.getErrorCode().name());
            record.setFailedAt(LocalDateTime.now());
            record.setFailureReason("Retry cancelled: " + suppEval.getDiagnosticMessage());
            deliveryRecordRepository.save(record);
            return suppEval;
        }

        // Re-check Module 15 consent if userId is associated with the delivery record
        if (record.getUserId() != null) {
            Notification linkedNotif = record.getNotificationId() != null
                    ? notificationRepository.findById(record.getNotificationId()).orElse(null)
                    : null;
            boolean isEssentialSecurity = "ESSENTIAL_SECURITY_AND_COMPLIANCE".equalsIgnoreCase(record.getEmailType());
            if (!isEssentialSecurity) {
                ConsentDecision consentDecision = consentPolicyEvaluator.evaluateForRetry(record.getUserId(), linkedNotif);
                if (!consentDecision.isAllowed() || !consentDecision.isEmailAllowed()) {
                    record.setSubmissionState(EmailSubmissionState.SUPPRESSED.name());
                    record.setStatus(NotificationDeliveryRecord.DeliveryStatus.SUPPRESSED);
                    record.setErrorCode(EmailDeliveryErrorCode.RECIPIENT_SUPPRESSED_CONSENT_WITHDRAWN.name());
                    record.setFailedAt(LocalDateTime.now());
                    record.setFailureReason("Retry cancelled due to consent withdrawal: " + consentDecision.getSuppressionReason());
                    deliveryRecordRepository.save(record);
                    return SuppressionEvaluationResult.builder()
                            .suppressed(true)
                            .errorCode(EmailDeliveryErrorCode.RECIPIENT_SUPPRESSED_CONSENT_WITHDRAWN)
                            .reason(SuppressionReason.CONSENT_WITHDRAWN)
                            .diagnosticMessage(record.getFailureReason())
                            .build();
                }
            }
        }

        return SuppressionEvaluationResult.builder()
                .suppressed(false)
                .errorCode(EmailDeliveryErrorCode.NONE)
                .diagnosticMessage("Eligible for bounded retry")
                .build();
    }

    /**
     * Computes bounded exponential backoff with jitter in milliseconds for retry attempt N.
     */
    public long computeExponentialBackoffWithJitterMs(int attemptNumber) {
        int boundedAttempt = Math.max(1, Math.min(attemptNumber, 10));
        long baseMs = Math.max(1L, emailProperties.getRetryBaseDelaySeconds()) * 1000L;
        long maxMs = Math.max(baseMs, emailProperties.getRetryMaxDelaySeconds() * 1000L);
        long expMs = Math.min(maxMs, baseMs * (1L << (boundedAttempt - 1)));
        long jitterMs = ThreadLocalRandom.current().nextLong(0L, Math.max(100L, expMs / 4));
        return Math.min(maxMs, expMs + jitterMs);
    }

    /**
     * Computes the deterministic HMAC-SHA256 signature for provider webhook verification.
     */
    public String computeWebhookSignature(
            long timestampEpochSeconds,
            String providerId,
            String providerEventId,
            String providerMessageId,
            String eventType) {
        String canonical = timestampEpochSeconds
                + "." + (providerId != null ? providerId.trim() : "")
                + "." + (providerEventId != null ? providerEventId.trim() : "")
                + "." + (providerMessageId != null ? providerMessageId.trim() : "")
                + "." + (eventType != null ? eventType.trim() : "");
        return hmacSha256Hex(emailProperties.getWebhookSigningSecret(), canonical);
    }

    /**
     * Computes keyed HMAC-SHA256 digest of a normalized recipient email address.
     */
    public String computeRecipientHmac(String normalizedEmail) {
        return hmacSha256Hex(emailProperties.getRecipientHmacSecret(), normalizeEmail(normalizedEmail));
    }

    public static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private EmailRecipientSuppression recordSoftBounceAndMaybeSuppress(
            String recipientEmail,
            Long tenantId,
            String providerId,
            String sourceEventId,
            String bounceCategory,
            String correlationId) {

        String normalizedEmail = normalizeEmail(recipientEmail);
        String recipientHash = computeRecipientHmac(normalizedEmail);
        String masked = EmailDeliveryService.maskEmail(normalizedEmail);
        int threshold = Math.max(1, emailProperties.getSoftBounceSuppressionThreshold());

        List<EmailRecipientSuppression> history =
                suppressionRepository.findByRecipientHashOrderByCreatedAtDesc(recipientHash);
        EmailRecipientSuppression tracker = history.stream()
                .filter(s -> s.getReason() == SuppressionReason.SOFT_BOUNCE_THRESHOLD_EXCEEDED)
                .findFirst()
                .orElse(null);

        if (tracker == null) {
            int initialCount = 1;
            SuppressionStatus initialStatus = initialCount >= threshold
                    ? SuppressionStatus.ACTIVE
                    : SuppressionStatus.UNSUPPRESSED;
            tracker = EmailRecipientSuppression.builder()
                    .recipientHash(recipientHash)
                    .maskedRecipient(masked)
                    .scopeType(SuppressionScope.GLOBAL)
                    .tenantId(tenantId)
                    .reason(SuppressionReason.SOFT_BOUNCE_THRESHOLD_EXCEEDED)
                    .bounceCategory(StringUtils.hasText(bounceCategory) ? bounceCategory : "MAILBOX_FULL_REPEATED")
                    .status(initialStatus)
                    .providerId(providerId)
                    .sourceEventId(sourceEventId)
                    .softBounceCount(initialCount)
                    .createdBy("WEBHOOK_SOFT_BOUNCE_TRACKER")
                    .correlationId(correlationId)
                    .build();
            return suppressionRepository.save(tracker);
        }

        int updatedCount = tracker.getSoftBounceCount() + 1;
        tracker.setSoftBounceCount(updatedCount);
        tracker.setSourceEventId(sourceEventId);
        tracker.setProviderId(providerId);
        if (updatedCount >= threshold) {
            tracker.setStatus(SuppressionStatus.ACTIVE);
        }
        return suppressionRepository.save(tracker);
    }

    private long parseAndValidateTimestamp(String timestampHeader, Long payloadTimestamp) {
        long ts;
        if (StringUtils.hasText(timestampHeader)) {
            try {
                ts = Long.parseLong(timestampHeader.trim());
            } catch (NumberFormatException ex) {
                metricWebhookRejectedSignatureOrReplay.incrementAndGet();
                throw new AccessDeniedException("Malformed X-HirrApp-Webhook-Timestamp header");
            }
        } else if (payloadTimestamp != null) {
            ts = payloadTimestamp;
        } else {
            metricWebhookRejectedSignatureOrReplay.incrementAndGet();
            throw new AccessDeniedException("Missing required webhook timestamp (X-HirrApp-Webhook-Timestamp)");
        }

        long nowEpochSec = Instant.now().getEpochSecond();
        long skew = Math.abs(nowEpochSec - ts);
        if (skew > emailProperties.getWebhookMaxClockSkewSeconds()) {
            metricWebhookRejectedSignatureOrReplay.incrementAndGet();
            throw new AccessDeniedException("Webhook timestamp outside allowed replay window (skew=" + skew + "s)");
        }
        return ts;
    }

    private boolean isProviderConfigRejection(String bounceSubType) {
        if (!StringUtils.hasText(bounceSubType)) {
            return false;
        }
        String upper = bounceSubType.trim().toUpperCase(Locale.ROOT);
        return upper.contains("PROVIDER_CONFIG")
                || upper.contains("INVALID_PROVIDER_CREDENTIALS")
                || upper.contains("UNVERIFIED_SENDER")
                || upper.contains("AUTH_FAILURE");
    }

    private EmailSubmissionState parseCurrentState(NotificationDeliveryRecord record) {
        if (StringUtils.hasText(record.getSubmissionState())) {
            try {
                return EmailSubmissionState.valueOf(record.getSubmissionState().trim());
            } catch (IllegalArgumentException ignored) {
            }
        }
        return switch (record.getStatus()) {
            case QUEUED -> EmailSubmissionState.REQUEST_RECEIVED;
            case SENT -> EmailSubmissionState.ACCEPTED;
            case DELIVERED -> EmailSubmissionState.CONFIRMED_DELIVERED;
            case FAILED -> EmailSubmissionState.PERMANENT_FAILURE;
            case SUPPRESSED -> EmailSubmissionState.SUPPRESSED;
        };
    }

    private EmailSubmissionState mapWebhookEventToSubmissionState(CanonicalDeliveryEventType eventType) {
        return switch (eventType) {
            case ACCEPTED -> EmailSubmissionState.ACCEPTED;
            case DELIVERED -> EmailSubmissionState.CONFIRMED_DELIVERED;
            case DEFERRED -> EmailSubmissionState.DEFERRED;
            case SOFT_BOUNCE -> EmailSubmissionState.SOFT_BOUNCED;
            case HARD_BOUNCE -> EmailSubmissionState.HARD_BOUNCED;
            case COMPLAINT -> EmailSubmissionState.COMPLAINED;
            case REJECTED -> EmailSubmissionState.PERMANENT_FAILURE;
        };
    }

    private EmailDeliveryErrorCode mapReasonToErrorCode(SuppressionReason reason) {
        if (reason == null) {
            return EmailDeliveryErrorCode.RECIPIENT_SUPPRESSED_ADMIN;
        }
        return switch (reason) {
            case HARD_BOUNCE -> EmailDeliveryErrorCode.RECIPIENT_SUPPRESSED_HARD_BOUNCE;
            case SPAM_COMPLAINT -> EmailDeliveryErrorCode.RECIPIENT_SUPPRESSED_COMPLAINT;
            case SOFT_BOUNCE_THRESHOLD_EXCEEDED -> EmailDeliveryErrorCode.RECIPIENT_SUPPRESSED_SOFT_BOUNCE_THRESHOLD;
            case CONSENT_WITHDRAWN -> EmailDeliveryErrorCode.RECIPIENT_SUPPRESSED_CONSENT_WITHDRAWN;
            case MANUAL_ADMIN -> EmailDeliveryErrorCode.RECIPIENT_SUPPRESSED_ADMIN;
        };
    }

    private String hmacSha256Hex(String secret, String message) {
        try {
            if (!StringUtils.hasText(secret)) {
                throw new IllegalStateException("Notification HMAC secret is not configured");
            }
            Mac mac = Mac.getInstance("HmacSHA256");
            byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
            mac.init(new SecretKeySpec(keyBytes, "HmacSHA256"));
            byte[] digest = mac.doFinal((message != null ? message : "").getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to compute HMAC-SHA256", ex);
        }
    }

    public long getMetricWebhookProcessed() {
        return metricWebhookProcessed.get();
    }

    public long getMetricWebhookDeduplicated() {
        return metricWebhookDeduplicated.get();
    }

    public long getMetricWebhookOutOfOrderIgnored() {
        return metricWebhookOutOfOrderIgnored.get();
    }

    public long getMetricWebhookRejectedSignatureOrReplay() {
        return metricWebhookRejectedSignatureOrReplay.get();
    }

    public long getMetricHardBouncesRecorded() {
        return metricHardBouncesRecorded.get();
    }

    public long getMetricSoftBouncesRecorded() {
        return metricSoftBouncesRecorded.get();
    }

    public long getMetricComplaintsRecorded() {
        return metricComplaintsRecorded.get();
    }

    public long getMetricSuppressionBlocks() {
        return metricSuppressionBlocks.get();
    }

    public long getMetricManualUnsuppressions() {
        return metricManualUnsuppressions.get();
    }
}

