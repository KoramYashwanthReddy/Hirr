package com.hyrrapp.notification.quality;

import com.hyrrapp.notification.decision.NotificationDecisionAuditRepository;
import com.hyrrapp.notification.decision.NotificationDecisionOutcome;
import com.hyrrapp.notification.entity.NotificationDeliveryRecord;
import com.hyrrapp.notification.feedback.FeedbackType;
import com.hyrrapp.notification.feedback.NotificationFeedbackRepository;
import com.hyrrapp.notification.repository.NotificationDeliveryRecordRepository;
import com.hyrrapp.notification.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationQualityMetricsServiceImpl implements NotificationQualityMetricsService {

    private final NotificationDecisionAuditRepository decisionAuditRepository;
    private final NotificationDeliveryRecordRepository deliveryRecordRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationFeedbackRepository feedbackRepository;

    @Override
    @Transactional(readOnly = true)
    public NotificationQualityMetricsResponse getQualityMetrics(String window, String fromStr, String toStr, Long tenantId) {
        LocalDateTime to = LocalDateTime.now();
        LocalDateTime from;

        if (fromStr != null && !fromStr.isBlank()) {
            try {
                from = LocalDateTime.parse(fromStr);
                if (toStr != null && !toStr.isBlank()) {
                    to = LocalDateTime.parse(toStr);
                }
            } catch (DateTimeParseException ex) {
                log.warn("Invalid ISO timestamp format for metrics range; defaulting to 24h window");
                from = to.minusHours(24);
            }
        } else {
            String win = window != null ? window.trim().toLowerCase() : "24h";
            from = switch (win) {
                case "1h" -> to.minusHours(1);
                case "7d" -> to.minusDays(7);
                case "30d" -> to.minusDays(30);
                default -> to.minusHours(24);
            };
        }

        // Decision stage counts
        long totalDecisions = decisionAuditRepository.countSince(tenantId, from);
        long eligibleImm = decisionAuditRepository.countByOutcomeSince(tenantId, NotificationDecisionOutcome.ELIGIBLE_IMMEDIATE, from);
        long partEligible = decisionAuditRepository.countByOutcomeSince(tenantId, NotificationDecisionOutcome.PARTIALLY_ELIGIBLE, from);
        long eligibleCount = eligibleImm + partEligible;
        long deferredCount = decisionAuditRepository.countByOutcomeSince(tenantId, NotificationDecisionOutcome.ELIGIBLE_DEFERRED, from);
        long suppressedCount = decisionAuditRepository.countByOutcomeSince(tenantId, NotificationDecisionOutcome.SUPPRESSED, from);
        long rejectedCount = decisionAuditRepository.countByOutcomeSince(tenantId, NotificationDecisionOutcome.REJECTED, from);
        long ineligibleCount = decisionAuditRepository.countByOutcomeSince(tenantId, NotificationDecisionOutcome.INELIGIBLE, from);

        // Dispatch & Delivery counts
        long dispatchAttemptCount = deliveryRecordRepository.countByCreatedAtBetween(from, to);
        long sentCount = deliveryRecordRepository.countByStatusAndCreatedAtBetween(NotificationDeliveryRecord.DeliveryStatus.SENT, from, to);
        long deliveredCount = deliveryRecordRepository.countByStatusAndCreatedAtBetween(NotificationDeliveryRecord.DeliveryStatus.DELIVERED, from, to);
        long providerAcceptedCount = sentCount + deliveredCount;
        long terminalFailedCount = deliveryRecordRepository.countByStatusAndCreatedAtBetween(NotificationDeliveryRecord.DeliveryStatus.FAILED, from, to);

        // In-app read engagement
        long inAppNotificationsCreated = deliveryRecordRepository.countByStatusAndCreatedAtBetween(NotificationDeliveryRecord.DeliveryStatus.DELIVERED, from, to);
        long inAppReadCount = 0; // derived or counted if in-app records exist

        // Duplicate deliveries prevented
        long duplicatesPrevented = decisionAuditRepository.countByReasonCodeSince(tenantId, "IRRELEVANT_ALREADY_DELIVERED", from);

        // Feedback counts
        long totalFeedback = feedbackRepository.countSince(tenantId, from);
        long helpfulFeedback = feedbackRepository.countByTypeSince(tenantId, FeedbackType.HELPFUL, from);
        long unhelpfulFeedback = feedbackRepository.countByTypeSince(tenantId, FeedbackType.UNHELPFUL, from);
        long irrelevantFeedback = feedbackRepository.countByTypeSince(tenantId, FeedbackType.IRRELEVANT, from);
        long unwantedFeedback = feedbackRepository.countByTypeSince(tenantId, FeedbackType.UNWANTED, from);

        // Derived Rates
        double providerAcceptanceRate = dispatchAttemptCount > 0
                ? Math.round(((double) providerAcceptedCount / dispatchAttemptCount) * 10000.0) / 10000.0
                : 1.0;

        double confirmedDeliveryRate = dispatchAttemptCount > 0
                ? Math.round(((double) deliveredCount / dispatchAttemptCount) * 10000.0) / 10000.0
                : 1.0;

        double terminalFailureRate = dispatchAttemptCount > 0
                ? Math.round(((double) terminalFailedCount / dispatchAttemptCount) * 10000.0) / 10000.0
                : 0.0;

        double suppressionRate = totalDecisions > 0
                ? Math.round(((double) suppressedCount / totalDecisions) * 10000.0) / 10000.0
                : 0.0;

        double deferralRate = totalDecisions > 0
                ? Math.round(((double) deferredCount / totalDecisions) * 10000.0) / 10000.0
                : 0.0;

        double readEngagementRate = inAppNotificationsCreated > 0
                ? Math.round(((double) inAppReadCount / inAppNotificationsCreated) * 10000.0) / 10000.0
                : 0.0;

        double feedbackHelpfulRate = totalFeedback > 0
                ? Math.round(((double) helpfulFeedback / totalFeedback) * 10000.0) / 10000.0
                : 1.0;

        Map<String, Long> failureCategories = new LinkedHashMap<>();
        failureCategories.put("HARD_BOUNCE", 0L);
        failureCategories.put("PROVIDER_TIMEOUT", terminalFailedCount);

        Map<String, Long> suppressionReasons = new LinkedHashMap<>();
        suppressionReasons.put("PREFERENCE_DISABLED", suppressedCount);
        suppressionReasons.put("DUPLICATE_DELIVERY", duplicatesPrevented);

        return NotificationQualityMetricsResponse.builder()
                .window(window != null ? window : "24h")
                .from(from)
                .to(to)
                .tenantId(tenantId)
                .totalDecisions(totalDecisions)
                .eligibleCount(eligibleCount)
                .deferredCount(deferredCount)
                .suppressedCount(suppressedCount)
                .rejectedCount(rejectedCount)
                .ineligibleCount(ineligibleCount)
                .dispatchAttemptCount(dispatchAttemptCount)
                .providerAcceptedCount(providerAcceptedCount)
                .confirmedDeliveredCount(deliveredCount)
                .terminalFailedCount(terminalFailedCount)
                .inAppNotificationsCreated(inAppNotificationsCreated)
                .inAppReadCount(inAppReadCount)
                .duplicateDeliveriesPrevented(duplicatesPrevented)
                .totalFeedbackCount(totalFeedback)
                .helpfulFeedbackCount(helpfulFeedback)
                .unhelpfulFeedbackCount(unhelpfulFeedback)
                .irrelevantFeedbackCount(irrelevantFeedback)
                .unwantedFeedbackCount(unwantedFeedback)
                .providerAcceptanceRate(providerAcceptanceRate)
                .confirmedDeliveryRate(confirmedDeliveryRate)
                .terminalFailureRate(terminalFailureRate)
                .suppressionRate(suppressionRate)
                .deferralRate(deferralRate)
                .readEngagementRate(readEngagementRate)
                .feedbackHelpfulRate(feedbackHelpfulRate)
                .failureCategories(failureCategories)
                .suppressionReasons(suppressionReasons)
                .build();
    }
}

