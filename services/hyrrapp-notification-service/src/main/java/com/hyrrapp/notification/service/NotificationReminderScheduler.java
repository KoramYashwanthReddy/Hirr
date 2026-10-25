package com.hyrrapp.notification.service;

import com.hyrrapp.notification.config.NotificationEmailProperties;
import com.hyrrapp.notification.entity.Notification;
import com.hyrrapp.notification.entity.NotificationDeliveryRecord;
import com.hyrrapp.notification.repository.NotificationDeliveryRecordRepository;
import com.hyrrapp.notification.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationReminderScheduler {

    private final NotificationDeliveryRecordRepository deliveryRecordRepository;
    private final NotificationRepository notificationRepository;
    private final EmailNotificationService emailNotificationService;
    private final NotificationEmailProperties emailProperties;

    /**
     * Periodically retries transient failed deliveries up to maxRetries.
     */
    @Scheduled(fixedDelay = 60000, initialDelay = 30000)
    public void retryFailedDeliveries() {
        int maxRetries = emailProperties.getMaxRetries();
        List<NotificationDeliveryRecord> failedRecords =
                deliveryRecordRepository.findByStatusAndAttemptCountLessThan(
                        NotificationDeliveryRecord.DeliveryStatus.FAILED, maxRetries);

        if (failedRecords.isEmpty()) {
            return;
        }

        log.info("Found {} failed delivery records eligible for bounded retry", failedRecords.size());
        for (NotificationDeliveryRecord record : failedRecords) {
            try {
                if (record.getNotificationId() != null) {
                    Notification notif = notificationRepository.findById(record.getNotificationId()).orElse(null);
                    if (notif != null) {
                        emailNotificationService.retryDeliveryRecord(record, notif);
                    }
                }
            } catch (Exception ex) {
                log.warn("Retry failed for delivery record ID {}: {}", record.getId(), ex.getMessage());
            }
        }
    }
}
