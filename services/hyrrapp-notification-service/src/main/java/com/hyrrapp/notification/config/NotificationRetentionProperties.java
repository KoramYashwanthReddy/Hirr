package com.hyrrapp.notification.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Module 12: Configurable Data Retention, Expiration & Cleanup Properties
 * for HirrApp Notification Service.
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "hyrrapp.notification.retention")
public class NotificationRetentionProperties {

    /**
     * Retention window (in days) for COMPLETED / user-read notifications.
     * Default: 90 days.
     */
    private int completedNotificationRetentionDays = 90;

    /**
     * Retention window (in days) for terminal FAILED, CANCELLED, and EXPIRED notifications.
     * Default: 30 days.
     */
    private int failedAndExpiredRetentionDays = 30;

    /**
     * Retention window (in days) for diagnostic channel delivery records.
     * Default: 60 days.
     */
    private int deliveryRecordRetentionDays = 60;

    /**
     * Maximum number of rows processed per cleanup or expiration batch to prevent long table locks.
     * Default: 100 rows.
     */
    private int cleanupBatchSize = 100;

    /**
     * Whether retention cleanup runs in dry-run (inspection-only) mode by default.
     */
    private boolean dryRunDefault = false;
}

