package com.hyrrapp.modules.billing.enforcement.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(
        name = "recruitment_usage_ledgers",
        indexes = {
                @Index(name = "idx_usage_ledger_company_feat", columnList = "company_id, feature_key"),
                @Index(name = "idx_usage_ledger_created", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecruitmentUsageLedgerEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "feature_key", nullable = false, length = 100)
    private String featureKey;

    @Column(name = "period_id", nullable = false)
    private Long periodId;

    @Column(name = "reservation_id", length = 64)
    private String reservationId;

    @Column(name = "delta_units", nullable = false)
    private Long deltaUnits;

    @Column(name = "balance_after", nullable = false)
    private Long balanceAfter;

    @Column(name = "action", nullable = false, length = 32)
    private String action;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "reason", length = 255)
    private String reason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }
}

