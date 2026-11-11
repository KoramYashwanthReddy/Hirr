package com.hyrrapp.modules.referral.ledger.period.entity;

import com.hyrrapp.modules.referral.ledger.period.enums.FinancialPeriodStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_financial_period_audit_logs",
        indexes = {
                @Index(name = "idx_ref_fin_period_audit", columnList = "financial_period_id, created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralFinancialPeriodAuditLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "financial_period_id", nullable = false)
    private Long financialPeriodId;

    @Column(name = "action", nullable = false, length = 64)
    private String action;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", length = 32)
    private FinancialPeriodStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", length = 32)
    private FinancialPeriodStatus newStatus;

    @Column(name = "performed_by_user_id")
    private Long performedByUserId;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

