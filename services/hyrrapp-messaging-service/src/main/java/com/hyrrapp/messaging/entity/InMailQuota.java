package com.hyrrapp.messaging.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "inmail_quotas",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_inmail_quota_user_cycle", columnNames = {"user_id", "billing_cycle_month"})
        },
        indexes = {
                @Index(name = "idx_inmail_quota_user", columnList = "user_id"),
                @Index(name = "idx_inmail_quota_cycle", columnList = "billing_cycle_month")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InMailQuota {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "billing_cycle_month", nullable = false, length = 7)
    private String billingCycleMonth;

    @Builder.Default
    @Column(name = "total_allowance", nullable = false)
    private int totalAllowance = 5;

    @Builder.Default
    @Column(name = "used_count", nullable = false)
    private int usedCount = 0;

    @Builder.Default
    @Column(name = "refunded_count", nullable = false)
    private int refundedCount = 0;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    public void prePersistOrUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public int getRemainingAllowance() {
        return Math.max(0, (totalAllowance + refundedCount) - usedCount);
    }
}
