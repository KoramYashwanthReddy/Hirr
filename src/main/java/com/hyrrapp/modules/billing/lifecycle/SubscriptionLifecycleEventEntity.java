package com.hyrrapp.modules.billing.lifecycle;

import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "billing_subscription_lifecycle_events", indexes = {
        @Index(name = "idx_lifecycle_event_sub", columnList = "subscription_id, created_at DESC"),
        @Index(name = "idx_lifecycle_event_account", columnList = "billing_account_id"),
        @Index(name = "idx_lifecycle_event_type", columnList = "event_type")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionLifecycleEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "subscription_id", nullable = false)
    private Long subscriptionId;

    @Column(name = "billing_account_id", nullable = false)
    private Long billingAccountId;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 64)
    private LifecycleEventType eventType;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 32)
    private SubscriptionStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", length = 32)
    private SubscriptionStatus toStatus;

    @Column(name = "effective_date")
    private LocalDateTime effectiveDate;

    @Column(name = "reason", length = 500)
    private String reason;

    @Column(name = "actor", nullable = false, length = 128)
    private String actor;

    @Column(name = "metadata_json", columnDefinition = "TEXT")
    private String metadataJson;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
