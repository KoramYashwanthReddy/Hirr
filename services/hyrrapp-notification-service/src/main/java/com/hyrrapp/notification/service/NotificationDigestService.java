package com.hyrrapp.notification.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.notification.delivery.EmailDeliveryRequest;
import com.hyrrapp.notification.delivery.EmailDeliveryResult;
import com.hyrrapp.notification.delivery.EmailDeliveryService;
import com.hyrrapp.notification.delivery.EmailSubmissionState;
import com.hyrrapp.notification.delivery.EmailSuppressionAndRecoveryService;
import com.hyrrapp.notification.dto.NotificationDigestBatchResponse;
import com.hyrrapp.notification.entity.*;
import com.hyrrapp.notification.repository.NotificationDigestBatchRepository;
import com.hyrrapp.notification.repository.NotificationDigestItemRepository;
import com.hyrrapp.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.notification.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Module 23: Notification Digest Service.
 * Implements batch aggregation, idempotency, deduplication, and email delivery for periodic digests.
 *
 * NOTE: Scheduled background execution in production relies on a distributed scheduler (Module 24).
 * Programmatic generation and verification are fully supported here.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationDigestService {

    private final NotificationDigestBatchRepository digestBatchRepository;
    private final NotificationDigestItemRepository digestItemRepository;
    private final NotificationPreferenceRepository preferenceRepository;
    private final NotificationRepository notificationRepository;
    private final EmailDeliveryService emailDeliveryService;
    private final EmailSuppressionAndRecoveryService suppressionService;
    private final NotificationConsentPolicyEvaluator consentPolicyEvaluator;

    /**
     * Generates a digest batch for an individual user for the given frequency and window.
     * Idempotent: repeated invocations with the same batch key return the existing batch.
     */
    @Transactional
    public NotificationDigestBatchResponse generateDigestForUser(
            Long userId,
            String frequency,
            LocalDateTime windowStart,
            LocalDateTime windowEnd,
            String correlationId
    ) {
        if (userId == null) {
            throw new IllegalArgumentException("userId is required for digest generation");
        }

        String effectiveFreq = (frequency != null && !frequency.isBlank()) ? frequency.toUpperCase() : "DAILY";
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime effectiveStart = windowStart != null ? windowStart : ("WEEKLY".equalsIgnoreCase(effectiveFreq) ? now.minusDays(7) : now.minusDays(1));
        LocalDateTime effectiveEnd = windowEnd != null ? windowEnd : now;

        NotificationPreference pref = preferenceRepository.findByUserId(userId).orElse(null);
        if (pref == null || !pref.isEnabled() || !pref.isDigestEnabled() || !pref.isEmailNotificationsEnabled()) {
            log.info("User ID {} is not eligible for email digest (disabled or opted out)", userId);
            return null;
        }

        String recipientEmail = pref.getUserEmail();
        if (recipientEmail == null || recipientEmail.isBlank()) {
            log.warn("User ID {} has no configured email address for digest delivery", userId);
            return null;
        }

        Long tenantId = InternalTenantContext.getCompanyId();
        String dateBucket = effectiveEnd.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        String batchKey = String.format("DIGEST:USER:%d:%s:%s", userId, effectiveFreq, dateBucket);

        // Idempotency: return existing batch if already generated
        Optional<NotificationDigestBatch> existingBatchOpt = digestBatchRepository.findByBatchKey(batchKey);
        if (existingBatchOpt.isPresent()) {
            log.info("Digest batch already exists for key '{}'; returning existing batch", batchKey);
            return NotificationDigestBatchResponse.fromEntity(existingBatchOpt.get());
        }

        // Query eligible notifications
        List<Notification> candidateNotifications = notificationRepository.findEligibleForDigest(
                userId, tenantId, effectiveStart, effectiveEnd, now
        );

        if (candidateNotifications.isEmpty()) {
            NotificationDigestBatch emptyBatch = NotificationDigestBatch.builder()
                    .userId(userId)
                    .tenantId(tenantId)
                    .recipientEmail(recipientEmail)
                    .batchKey(batchKey)
                    .frequency(effectiveFreq)
                    .status("EMPTY")
                    .itemCount(0)
                    .windowStart(effectiveStart)
                    .windowEnd(effectiveEnd)
                    .processedAt(now)
                    .build();
            emptyBatch = digestBatchRepository.save(emptyBatch);
            log.info("Digest batch {} for user ID {} has 0 items; marked as EMPTY", emptyBatch.getId(), userId);
            return NotificationDigestBatchResponse.fromEntity(emptyBatch);
        }

        // Filter out already digested notifications
        List<Long> candidateIds = candidateNotifications.stream().map(Notification::getId).toList();
        Set<Long> alreadyDigested = digestItemRepository.findAlreadyDigestedNotificationIds(candidateIds);

        List<Notification> eligibleList = candidateNotifications.stream()
                .filter(n -> !alreadyDigested.contains(n.getId()))
                .filter(n -> {
                    // Exclude essential security & compliance notifications (they are sent immediately)
                    NotificationConsentPolicyEvaluator.CommunicationPurpose purpose = consentPolicyEvaluator.classifyPurpose(n.getType());
                    return purpose != NotificationConsentPolicyEvaluator.CommunicationPurpose.ESSENTIAL_SECURITY_AND_COMPLIANCE;
                })
                .toList();

        if (eligibleList.isEmpty()) {
            NotificationDigestBatch emptyBatch = NotificationDigestBatch.builder()
                    .userId(userId)
                    .tenantId(tenantId)
                    .recipientEmail(recipientEmail)
                    .batchKey(batchKey)
                    .frequency(effectiveFreq)
                    .status("EMPTY")
                    .itemCount(0)
                    .windowStart(effectiveStart)
                    .windowEnd(effectiveEnd)
                    .processedAt(now)
                    .build();
            emptyBatch = digestBatchRepository.save(emptyBatch);
            return NotificationDigestBatchResponse.fromEntity(emptyBatch);
        }

        // Create Digest Batch Record in PROCESSING state
        NotificationDigestBatch batch = NotificationDigestBatch.builder()
                .userId(userId)
                .tenantId(tenantId)
                .recipientEmail(recipientEmail)
                .batchKey(batchKey)
                .frequency(effectiveFreq)
                .status("PROCESSING")
                .itemCount(eligibleList.size())
                .windowStart(effectiveStart)
                .windowEnd(effectiveEnd)
                .build();
        batch = digestBatchRepository.save(batch);

        // Record items in association table
        for (Notification n : eligibleList) {
            NotificationDigestItem item = NotificationDigestItem.builder()
                    .batchId(batch.getId())
                    .notificationId(n.getId())
                    .build();
            digestItemRepository.save(item);
        }

        // Pre-send suppression check (Module 22)
        var suppressionCheck = suppressionService.evaluateSuppression(
                recipientEmail, tenantId, "DIGEST_SUMMARY"
        );
        if (suppressionCheck.isSuppressed()) {
            batch.setStatus("SUPPRESSED");
            batch.setErrorReason("Recipient email is on suppression list: " + suppressionCheck.getReason());
            batch.setProcessedAt(LocalDateTime.now());
            batch = digestBatchRepository.save(batch);
            log.warn("Digest delivery suppressed for user ID {} to {}: {}", userId, recipientEmail, suppressionCheck.getReason());
            return NotificationDigestBatchResponse.fromEntity(batch);
        }

        // Render Digest Email
        String subject = String.format("Your HirrApp %s Digest (%d updates)",
                "WEEKLY".equalsIgnoreCase(effectiveFreq) ? "Weekly" : "Daily",
                eligibleList.size()
        );
        String htmlBody = buildDigestHtml(eligibleList, effectiveFreq);
        String plainTextBody = buildDigestPlainText(eligibleList, effectiveFreq);

        String deliveryRequestId = "digest-" + UUID.randomUUID();
        EmailDeliveryRequest deliveryRequest = EmailDeliveryRequest.builder()
                .deliveryRequestId(deliveryRequestId)
                .userId(userId)
                .tenantId(tenantId)
                .recipientEmail(recipientEmail)
                .subject(subject)
                .htmlBody(htmlBody)
                .plainTextBody(plainTextBody)
                .emailType("DIGEST_SUMMARY")
                .build();

        try {
            EmailDeliveryResult deliveryResult = emailDeliveryService.submitDelivery(deliveryRequest);
            if (deliveryResult.getSubmissionState() == EmailSubmissionState.ACCEPTED
                    || deliveryResult.getSubmissionState() == EmailSubmissionState.SIMULATED_SANDBOX) {
                batch.setStatus("DELIVERED");
                batch.setDeliveryRecordId(deliveryResult.getDeliveryRecordId());
                batch.setProcessedAt(LocalDateTime.now());
                log.info("Digest batch {} successfully submitted to email provider for user ID {}", batch.getId(), userId);
            } else {
                batch.setStatus("FAILED");
                batch.setErrorReason(deliveryResult.getSanitizedDiagnosticMessage());
                batch.setProcessedAt(LocalDateTime.now());
                log.warn("Digest delivery submission failed for user ID {}: {}", userId, deliveryResult.getSanitizedDiagnosticMessage());
            }
        } catch (Exception ex) {
            batch.setStatus("FAILED");
            batch.setErrorReason(ex.getMessage());
            batch.setProcessedAt(LocalDateTime.now());
            log.error("Exception submitting digest email for user ID {}: {}", userId, ex.getMessage(), ex);
        }

        batch = digestBatchRepository.save(batch);
        return NotificationDigestBatchResponse.fromEntity(batch);
    }

    /**
     * Batch iteration over all users who opted into digests for the specified frequency.
     * Note: Scheduled triggering belongs to Module 24; this method provides the programmatic engine.
     */
    @Transactional
    public int processAllEligibleDigests(String frequency) {
        String effectiveFreq = (frequency != null && !frequency.isBlank()) ? frequency.toUpperCase() : "DAILY";
        List<NotificationPreference> optedIn = preferenceRepository.findByDigestEnabledTrue();
        int processedCount = 0;

        for (NotificationPreference pref : optedIn) {
            if (effectiveFreq.equalsIgnoreCase(pref.getDigestFrequency())) {
                try {
                    NotificationDigestBatchResponse res = generateDigestForUser(
                            pref.getUserId(), effectiveFreq, null, null, UUID.randomUUID().toString()
                    );
                    if (res != null) {
                        processedCount++;
                    }
                } catch (Exception ex) {
                    log.error("Failed processing digest for user ID {}: {}", pref.getUserId(), ex.getMessage());
                }
            }
        }

        log.info("Processed {} eligible digest batches for frequency {}", processedCount, effectiveFreq);
        return processedCount;
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationDigestBatchResponse> getDigestBatches(Long userId, Pageable pageable) {
        Long tenantId = InternalTenantContext.getCompanyId();
        Page<NotificationDigestBatch> page = digestBatchRepository.findTenantSafeByUserId(userId, tenantId, pageable);
        return PageResponse.of(page, NotificationDigestBatchResponse::fromEntity);
    }

    @Transactional(readOnly = true)
    public NotificationDigestBatchResponse getDigestBatchById(Long id, Long userId) {
        NotificationDigestBatch batch = digestBatchRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("NotificationDigestBatch", "id", id));
        return NotificationDigestBatchResponse.fromEntity(batch);
    }

    private String buildDigestHtml(List<Notification> items, String frequency) {
        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html><html><head><meta charset='UTF-8'>");
        sb.append("<style>");
        sb.append("body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; background: #F8FAFC; margin: 0; padding: 24px; color: #1E293B; }");
        sb.append(".container { max-width: 600px; margin: 0 auto; background: #FFFFFF; border-radius: 8px; border: 1px solid #E2E8F0; overflow: hidden; }");
        sb.append(".header { background: #0A66C2; padding: 20px 24px; color: #FFFFFF; }");
        sb.append(".header h1 { margin: 0; font-size: 20px; font-weight: 700; }");
        sb.append(".content { padding: 24px; }");
        sb.append(".item { padding: 14px 0; border-bottom: 1px solid #F1F5F9; }");
        sb.append(".item:last-child { border-bottom: none; }");
        sb.append(".item-title { font-weight: 600; font-size: 15px; color: #0F172A; margin-bottom: 4px; }");
        sb.append(".item-desc { font-size: 13px; color: #475569; margin-bottom: 4px; }");
        sb.append(".item-time { font-size: 11px; color: #94A3B8; }");
        sb.append(".footer { padding: 16px 24px; background: #F8FAFC; border-top: 1px solid #E2E8F0; text-align: center; font-size: 12px; color: #64748B; }");
        sb.append("</style></head><body>");
        sb.append("<div class='container'>");
        sb.append("<div class='header'><h1>HirrApp ").append(escapeHtml(frequency)).append(" Notification Digest</h1></div>");
        sb.append("<div class='content'>");
        sb.append("<p style='margin-top:0; color:#475569;'>Here is a summary of your recent activity and notifications:</p>");

        for (Notification n : items) {
            sb.append("<div class='item'>");
            sb.append("<div class='item-title'>").append(escapeHtml(n.getTitle())).append("</div>");
            sb.append("<div class='item-desc'>").append(escapeHtml(n.getMessage())).append("</div>");
            sb.append("<div class='item-time'>").append(n.getCreatedAt() != null ? n.getCreatedAt().toString() : "").append("</div>");
            sb.append("</div>");
        }

        sb.append("</div>");
        sb.append("<div class='footer'>To adjust your notification frequency or quiet hours, visit your HirrApp Notification Settings.</div>");
        sb.append("</div></body></html>");
        return sb.toString();
    }

    private String buildDigestPlainText(List<Notification> items, String frequency) {
        StringBuilder sb = new StringBuilder();
        sb.append("HirrApp ").append(frequency).append(" Notification Digest\n\n");
        sb.append("Here is a summary of your recent notifications:\n\n");
        for (Notification n : items) {
            sb.append("- ").append(n.getTitle()).append(": ").append(n.getMessage()).append(" (")
                    .append(n.getCreatedAt() != null ? n.getCreatedAt().toString() : "")
                    .append(")\n");
        }
        sb.append("\nTo adjust your notification frequency or quiet hours, visit your HirrApp Notification Settings.\n");
        return sb.toString();
    }

    private String escapeHtml(String input) {
        if (input == null) return "";
        return input.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#x27;");
    }
}
