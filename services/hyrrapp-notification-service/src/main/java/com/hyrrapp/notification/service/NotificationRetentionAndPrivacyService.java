package com.hyrrapp.notification.service;

import com.hyrrapp.notification.config.NotificationRetentionProperties;
import com.hyrrapp.notification.entity.Notification;
import com.hyrrapp.notification.entity.NotificationDeliveryRecord;
import com.hyrrapp.notification.entity.NotificationLifecycleStatus;
import com.hyrrapp.notification.repository.NotificationDeliveryRecordRepository;
import com.hyrrapp.notification.repository.NotificationRepository;
import lombok.Builder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Module 12: Notification Data Retention, Expiration, Deletion & Privacy Service.
 *
 * Enforces:
 * 1. Explicit separation between EXPIRATION (transitioning overdue active notifications to EXPIRED
 *    while preserving audit rows) and RETENTION PURGE (bounded-batch deletion of aged terminal records).
 * 2. Dry-run inspection mode for safe operational verification before physical deletion.
 * 3. Data minimization and PII scrubbing/masking for diagnostic logs and sanitized records.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationRetentionAndPrivacyService {

    private static final Set<NotificationLifecycleStatus> ACTIVE_EXPIRABLE_STATUSES = EnumSet.of(
            NotificationLifecycleStatus.ACCEPTED,
            NotificationLifecycleStatus.PENDING,
            NotificationLifecycleStatus.PROCESSING
    );

    private static final Set<NotificationLifecycleStatus> COMPLETED_TERMINAL_STATUSES = EnumSet.of(
            NotificationLifecycleStatus.COMPLETED
    );

    private static final Set<NotificationLifecycleStatus> FAILED_CANCELLED_EXPIRED_STATUSES = EnumSet.of(
            NotificationLifecycleStatus.FAILED,
            NotificationLifecycleStatus.CANCELLED,
            NotificationLifecycleStatus.EXPIRED
    );

    private final NotificationRepository notificationRepository;
    private final NotificationDeliveryRecordRepository deliveryRecordRepository;
    private final NotificationLifecycleManager lifecycleManager;
    private final NotificationRetentionProperties retentionProperties;

    /**
     * Transitions active notifications whose expiresAt is strictly before referenceTime
     * into the terminal EXPIRED lifecycle state without deleting the rows.
     */
    @Transactional
    public int expireOverdueNotifications(LocalDateTime referenceTime) {
        return expireOverdueNotifications(referenceTime, retentionProperties.getCleanupBatchSize());
    }

    @Transactional
    public int expireOverdueNotifications(LocalDateTime referenceTime, int batchSize) {
        LocalDateTime effectiveNow = referenceTime != null ? referenceTime : LocalDateTime.now();
        int boundedBatch = Math.max(1, batchSize);

        List<Notification> overdue = notificationRepository.findExpiredActiveNotifications(
                effectiveNow,
                ACTIVE_EXPIRABLE_STATUSES,
                PageRequest.of(0, boundedBatch)
        );

        for (Notification notification : overdue) {
            lifecycleManager.transition(
                    notification,
                    NotificationLifecycleStatus.EXPIRED,
                    "Notification validity window expired before completion"
            );
        }

        if (!overdue.isEmpty()) {
            notificationRepository.saveAll(overdue);
            log.info("Expired {} overdue notifications at referenceTime={}", overdue.size(), effectiveNow);
        }
        return overdue.size();
    }

    /**
     * Evaluates or executes bounded-batch retention cleanup across completed notifications,
     * failed/cancelled/expired notifications, and delivery audit records.
     * Never deletes active (ACCEPTED, PENDING, PROCESSING) notifications.
     */
    @Transactional
    public RetentionCleanupResult purgeRetainedData(LocalDateTime referenceTime, boolean dryRun) {
        return purgeRetainedData(referenceTime, retentionProperties.getCleanupBatchSize(), dryRun);
    }

    @Transactional
    public RetentionCleanupResult purgeRetainedData(LocalDateTime referenceTime, int batchSize, boolean dryRun) {
        LocalDateTime effectiveNow = referenceTime != null ? referenceTime : LocalDateTime.now();
        int boundedBatch = Math.max(1, batchSize);

        LocalDateTime completedCutoff = effectiveNow.minusDays(
                Math.max(1, retentionProperties.getCompletedNotificationRetentionDays()));
        LocalDateTime failedExpiredCutoff = effectiveNow.minusDays(
                Math.max(1, retentionProperties.getFailedAndExpiredRetentionDays()));
        LocalDateTime deliveryRecordCutoff = effectiveNow.minusDays(
                Math.max(1, retentionProperties.getDeliveryRecordRetentionDays()));

        List<Notification> eligibleCompleted = notificationRepository.findNotificationsEligibleForRetentionPurge(
                COMPLETED_TERMINAL_STATUSES,
                completedCutoff,
                PageRequest.of(0, boundedBatch)
        );

        List<Notification> eligibleFailedOrExpired = notificationRepository.findNotificationsEligibleForRetentionPurge(
                FAILED_CANCELLED_EXPIRED_STATUSES,
                failedExpiredCutoff,
                PageRequest.of(0, boundedBatch)
        );

        List<NotificationDeliveryRecord> eligibleDeliveryRecords = deliveryRecordRepository
                .findDeliveryRecordsEligibleForRetentionPurge(
                        deliveryRecordCutoff,
                        PageRequest.of(0, boundedBatch)
                );

        if (!dryRun) {
            if (!eligibleCompleted.isEmpty()) {
                notificationRepository.deleteAllInBatch(eligibleCompleted);
            }
            if (!eligibleFailedOrExpired.isEmpty()) {
                notificationRepository.deleteAllInBatch(eligibleFailedOrExpired);
            }
            if (!eligibleDeliveryRecords.isEmpty()) {
                deliveryRecordRepository.deleteAllInBatch(eligibleDeliveryRecords);
            }
            log.info("Retention cleanup executed (dryRun=false): completedDeleted={}, failedOrExpiredDeleted={}, deliveryRecordsDeleted={}",
                    eligibleCompleted.size(), eligibleFailedOrExpired.size(), eligibleDeliveryRecords.size());
        } else {
            log.info("Retention cleanup dry-run (dryRun=true): completedEligible={}, failedOrExpiredEligible={}, deliveryRecordsEligible={}",
                    eligibleCompleted.size(), eligibleFailedOrExpired.size(), eligibleDeliveryRecords.size());
        }

        return RetentionCleanupResult.builder()
                .dryRun(dryRun)
                .referenceTime(effectiveNow)
                .completedNotificationsProcessed(eligibleCompleted.size())
                .failedAndExpiredNotificationsProcessed(eligibleFailedOrExpired.size())
                .deliveryRecordsProcessed(eligibleDeliveryRecords.size())
                .build();
    }

    /**
     * Scrubs PII (email address) from a terminal notification while preserving structural audit metadata.
     */
    @Transactional
    public Notification anonymizeNotificationPii(Notification notification) {
        if (notification == null) {
            return null;
        }
        notification.setUserEmail(maskEmailForDiagnostics(notification.getUserEmail()));
        return notificationRepository.save(notification);
    }

    /**
     * Masks an email address for privacy-safe diagnostic logging and anonymized storage.
     * Example: "candidate@example.com" -> "c***e@example.com"
     */
    public static String maskEmailForDiagnostics(String email) {
        if (email == null || email.isBlank()) {
            return "[redacted]";
        }
        String trimmed = email.trim();
        int atIndex = trimmed.indexOf('@');
        if (atIndex <= 0 || atIndex == trimmed.length() - 1) {
            return "***";
        }
        String local = trimmed.substring(0, atIndex);
        String domain = trimmed.substring(atIndex);
        if (local.length() <= 2) {
            return local.charAt(0) + "***" + domain;
        }
        return local.charAt(0) + "***" + local.charAt(local.length() - 1) + domain;
    }

    @Getter
    @Builder
    public static class RetentionCleanupResult {
        private final boolean dryRun;
        private final LocalDateTime referenceTime;
        private final int completedNotificationsProcessed;
        private final int failedAndExpiredNotificationsProcessed;
        private final int deliveryRecordsProcessed;

        public int getTotalProcessed() {
            return completedNotificationsProcessed + failedAndExpiredNotificationsProcessed + deliveryRecordsProcessed;
        }
    }
}

