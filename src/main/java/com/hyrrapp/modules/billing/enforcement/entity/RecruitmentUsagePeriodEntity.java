package com.hyrrapp.modules.billing.enforcement.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(
        name = "recruitment_usage_periods",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_recruitment_usage_period", columnNames = {"company_id", "feature_key", "period_start"})
        },
        indexes = {
                @Index(name = "idx_usage_period_company_feat", columnList = "company_id, feature_key"),
                @Index(name = "idx_usage_period_end", columnList = "period_end")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecruitmentUsagePeriodEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "feature_key", nullable = false, length = 100)
    private String featureKey;

    @Column(name = "period_start", nullable = false)
    private Instant periodStart;

    @Column(name = "period_end", nullable = false)
    private Instant periodEnd;

    @Column(name = "quota_limit", nullable = false)
    private Long quotaLimit;

    @Builder.Default
    @Column(name = "committed_usage", nullable = false)
    private Long committedUsage = 0L;

    @Builder.Default
    @Column(name = "active_reserved_usage", nullable = false)
    private Long activeReservedUsage = 0L;

    @Version
    @Column(name = "version")
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        updatedAt = createdAt;
        if (committedUsage == null) {
            committedUsage = 0L;
        }
        if (activeReservedUsage == null) {
            activeReservedUsage = 0L;
        }
    }

    @PreUpdate
    public void onPreUpdate() {
        updatedAt = Instant.now();
    }

    public long getEffectiveUsage() {
        return (committedUsage != null ? committedUsage : 0L) + (activeReservedUsage != null ? activeReservedUsage : 0L);
    }

    public long getRemainingUnits() {
        long effective = getEffectiveUsage();
        long limit = quotaLimit != null ? quotaLimit : 0L;
        return Math.max(0L, limit - effective);
    }

    public boolean canReserve(long units) {
        if (units <= 0) {
            return true;
        }
        long effective = getEffectiveUsage();
        long limit = quotaLimit != null ? quotaLimit : 0L;
        return (effective + units) <= limit;
    }
}

