package com.hyrrapp.modules.billing.metering;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "billing_usage_records",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_usage_record_idempotency", columnNames = {"billing_account_id", "metric_key", "idempotency_key"})
        },
        indexes = {
                @Index(name = "idx_usage_rec_acc_metric_time", columnList = "billing_account_id, metric_key, event_timestamp DESC"),
                @Index(name = "idx_usage_rec_acc_time", columnList = "billing_account_id, event_timestamp DESC"),
                @Index(name = "idx_usage_rec_metric", columnList = "metric_key, event_timestamp DESC"),
                @Index(name = "idx_usage_rec_idempotency", columnList = "idempotency_key"),
                @Index(name = "idx_usage_rec_resource", columnList = "resource_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UsageRecordEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "billing_account_id", nullable = false)
    private Long billingAccountId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "metric_key", nullable = false, length = 100)
    private String metricKey;

    @Column(name = "quantity", nullable = false, precision = 18, scale = 4)
    private BigDecimal quantity;

    @Column(name = "measurement_unit", length = 50)
    private String measurementUnit;

    @Column(name = "event_timestamp", nullable = false)
    private LocalDateTime eventTimestamp;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "source_type", nullable = false, length = 50)
    @Builder.Default
    private String sourceType = "API";

    @Column(name = "source_event_id", length = 150)
    private String sourceEventId;

    @Column(name = "idempotency_key", nullable = false, length = 200)
    private String idempotencyKey;

    @Column(name = "resource_id", length = 100)
    private String resourceId;

    @Column(name = "billing_period_start")
    private LocalDateTime billingPeriodStart;

    @Column(name = "billing_period_end")
    private LocalDateTime billingPeriodEnd;

    @Column(name = "subscription_id")
    private Long subscriptionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private UsageRecordStatus status = UsageRecordStatus.RECORDED;

    @Column(name = "reversal_of_record_id")
    private Long reversalOfRecordId;

    @Column(name = "metadata_json", columnDefinition = "TEXT")
    private String metadataJson;

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (eventTimestamp == null) eventTimestamp = createdAt;
        if (status == null) status = UsageRecordStatus.RECORDED;
        if (sourceType == null) sourceType = "API";
    }
}
