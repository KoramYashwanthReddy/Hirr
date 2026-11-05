package com.hyrrapp.notification.recovery;

import com.hyrrapp.notification.entity.Notification;
import com.hyrrapp.notification.entity.NotificationDeliveryRecord;
import com.hyrrapp.notification.entity.NotificationDeliveryRecord.DeliveryStatus;
import com.hyrrapp.notification.entity.NotificationLifecycleStatus;
import com.hyrrapp.notification.repository.NotificationDeliveryRecordRepository;
import com.hyrrapp.notification.repository.NotificationRepository;
import com.hyrrapp.notification.service.NotificationLifecycleManager;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Module 38: In-flight event and delivery reconciliation service.
 * Reconciles interrupted notifications and outbox/inbox records following disaster recovery
 * to prevent duplicate email sends, out-of-order dispatch, or notification storms.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationDeliveryReconciliationService {

    private final NotificationRepository notificationRepository;
    private final NotificationDeliveryRecordRepository deliveryRecordRepository;
    private final org.springframework.beans.factory.ObjectProvider<NotificationLifecycleManager> lifecycleManagerProvider;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReconciliationSummary {
        private int totalEvaluated;
        private int reconciledCompleted;
        private int duplicatesPrevented;
        private int expiredCount;
        private int cancelledCount;
        private int retainedPendingCount;
        private LocalDateTime executionTime;
        private List<String> details;
    }

    /**
     * Executes safe post-restoration reconciliation on in-flight notifications.
     */
    @Transactional
    public ReconciliationSummary reconcileInFlightDeliveries(int maxBatchSize, int staleProcessingThresholdMinutes) {
        int batchSize = Math.clamp(maxBatchSize, 1, 1000);
        int thresholdMins = Math.max(staleProcessingThresholdMinutes, 5);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime staleCutoff = now.minusMinutes(thresholdMins);

        List<Notification> processingCandidates = notificationRepository.findByLifecycleStatus(
                NotificationLifecycleStatus.PROCESSING, PageRequest.of(0, batchSize)).getContent();
        List<Notification> pendingCandidates = notificationRepository.findByLifecycleStatus(
                NotificationLifecycleStatus.PENDING, PageRequest.of(0, batchSize)).getContent();

        List<Notification> allCandidates = new ArrayList<>();
        allCandidates.addAll(processingCandidates);
        allCandidates.addAll(pendingCandidates);

        int reconciledCompleted = 0;
        int duplicatesPrevented = 0;
        int expiredCount = 0;
        int cancelledCount = 0;
        int retainedPendingCount = 0;
        List<String> details = new ArrayList<>();

        var lifecycleManager = lifecycleManagerProvider != null ? lifecycleManagerProvider.getIfAvailable() : null;

        for (Notification notif : allCandidates) {
            // Check expiry first
            if (notif.getExpiresAt() != null && notif.getExpiresAt().isBefore(now)) {
                if (lifecycleManager != null) {
                    lifecycleManager.transition(notif, NotificationLifecycleStatus.EXPIRED,
                            "Expired prior to or during recovery reconciliation");
                } else {
                    notif.setLifecycleStatus(NotificationLifecycleStatus.EXPIRED);
                }
                notificationRepository.save(notif);
                expiredCount++;
                details.add(String.format("Notification %d marked EXPIRED (expiry: %s)", notif.getId(), notif.getExpiresAt()));
                continue;
            }

            // Check if a delivery record already exists for this notification (or idempotency key)
            Optional<NotificationDeliveryRecord> deliveryOpt = Optional.empty();
            if (notif.getIdempotencyKey() != null && !notif.getIdempotencyKey().isBlank()) {
                deliveryOpt = deliveryRecordRepository.findByIdempotencyKey(notif.getIdempotencyKey());
            }

            if (deliveryOpt.isPresent()) {
                NotificationDeliveryRecord rec = deliveryOpt.get();
                if (rec.getStatus() == DeliveryStatus.DELIVERED || rec.getStatus() == DeliveryStatus.SENT) {
                    // Delivery already succeeded previously; prevent duplicate dispatch
                    if (lifecycleManager != null) {
                        lifecycleManager.transition(notif, NotificationLifecycleStatus.COMPLETED,
                                "Reconciled post-recovery: delivery confirmed in delivery records, duplicate dispatch prevented");
                    } else {
                        notif.setLifecycleStatus(NotificationLifecycleStatus.COMPLETED);
                    }
                    notificationRepository.save(notif);
                    reconciledCompleted++;
                    duplicatesPrevented++;
                    details.add(String.format("Notification %d marked COMPLETED; existing delivery record found (%s), duplicate prevented",
                            notif.getId(), rec.getStatus()));
                    continue;
                } else if (rec.getStatus() == DeliveryStatus.FAILED || rec.getStatus() == DeliveryStatus.SUPPRESSED) {
                    if (lifecycleManager != null) {
                        lifecycleManager.transition(notif, NotificationLifecycleStatus.FAILED,
                                "Reconciled post-recovery: existing delivery record marked as " + rec.getStatus());
                    } else {
                        notif.setLifecycleStatus(NotificationLifecycleStatus.FAILED);
                    }
                    notificationRepository.save(notif);
                    cancelledCount++;
                    details.add(String.format("Notification %d marked FAILED to mirror delivery record status %s",
                            notif.getId(), rec.getStatus()));
                    continue;
                }
            }

            // If stuck in PROCESSING longer than staleCutoff and no confirmation found, fail-safe cancel or defer
            if (notif.getLifecycleStatus() == NotificationLifecycleStatus.PROCESSING) {
                LocalDateTime updated = notif.getUpdatedAt() != null ? notif.getUpdatedAt() : notif.getCreatedAt();
                if (updated != null && updated.isBefore(staleCutoff)) {
                    if (lifecycleManager != null) {
                        lifecycleManager.transition(notif, NotificationLifecycleStatus.FAILED,
                                "Reconciled post-recovery: stale in-flight processing state without confirmation, marked FAILED to prevent duplicate dispatch or email storm");
                    } else {
                        notif.setLifecycleStatus(NotificationLifecycleStatus.FAILED);
                    }
                    notificationRepository.save(notif);
                    cancelledCount++;
                    duplicatesPrevented++;
                    details.add(String.format("Notification %d in stale PROCESSING state cancelled to prevent duplicates (updated: %s)",
                            notif.getId(), updated));
                    continue;
                }
            }

            // Otherwise, keep in PENDING for orderly processing once recovery completes
            retainedPendingCount++;
        }

        ReconciliationSummary summary = ReconciliationSummary.builder()
                .totalEvaluated(allCandidates.size())
                .reconciledCompleted(reconciledCompleted)
                .duplicatesPrevented(duplicatesPrevented)
                .expiredCount(expiredCount)
                .cancelledCount(cancelledCount)
                .retainedPendingCount(retainedPendingCount)
                .executionTime(now)
                .details(details)
                .build();

        log.info("Disaster recovery reconciliation completed: evaluated={}, reconciledCompleted={}, duplicatesPrevented={}, expired={}, cancelled={}, retainedPending={}",
                summary.getTotalEvaluated(), summary.getReconciledCompleted(), summary.getDuplicatesPrevented(),
                summary.getExpiredCount(), summary.getCancelledCount(), summary.getRetainedPendingCount());

        return summary;
    }
}
