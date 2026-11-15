package com.hyrrapp.modules.support.notification.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "support_notification_deliveries")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationDeliveryEntity {

    @Id
    @Column(name = "delivery_id", length = 64)
    private String deliveryId;

    @Column(name = "notification_record_id", length = 64, nullable = false)
    private String notificationRecordId;

    @Column(name = "channel", length = 32, nullable = false)
    private String channel; // IN_APP, EMAIL

    @Column(name = "destination", length = 255, nullable = false)
    private String destination;

    @Column(name = "status", length = 32, nullable = false)
    private String status; // DELIVERED, FAILED, SUPPRESSED

    @Column(name = "failure_category", length = 64, nullable = false)
    private String failureCategory; // NONE, TIMEOUT, PROVIDER_UNAVAILABLE, INVALID_RECIPIENT, POLICY_SUPPRESSED, QUIET_HOURS_SUPPRESSED

    @Column(name = "failure_summary", length = 500)
    private String failureSummary;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(name = "created_at")
    private Instant createdAt;

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) createdAt = Instant.now();
        if (status == null) status = "DELIVERED";
        if (failureCategory == null) failureCategory = "NONE";
    }
}

