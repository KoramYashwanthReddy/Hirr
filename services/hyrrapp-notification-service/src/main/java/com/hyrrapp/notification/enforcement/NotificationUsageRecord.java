package com.hyrrapp.notification.enforcement;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Module 28: Durable PostgreSQL Entity for Concurrency-Safe Usage Quotas.
 * Stores consumed and reserved quota counters for a tenant and feature within a billing period.
 */
@Entity
@Table(
        name = "notification_usage_records",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_notif_usage_tenant_feature_period",
                        columnNames = {"tenant_id", "feature_key", "period_key"}
                )
        },
        indexes = {
                @Index(name = "idx_notif_usage_tenant_period", columnList = "tenant_id, period_key")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationUsageRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "feature_key", nullable = false, length = 64)
    private String featureKey;

    @Column(name = "period_key", nullable = false, length = 32)
    private String periodKey;

    @Column(name = "quota_limit", nullable = false)
    @Builder.Default
    private int quotaLimit = 0;

    @Column(name = "consumed_count", nullable = false)
    @Builder.Default
    private int consumedCount = 0;

    @Column(name = "reserved_count", nullable = false)
    @Builder.Default
    private int reservedCount = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @PreUpdate
    public void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public int getAvailableQuota() {
        int available = quotaLimit - (consumedCount + reservedCount);
        return Math.max(available, 0);
    }
}

