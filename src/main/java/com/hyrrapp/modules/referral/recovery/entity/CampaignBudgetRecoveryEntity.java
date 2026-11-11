package com.hyrrapp.modules.referral.recovery.entity;

import com.hyrrapp.modules.referral.budget.entity.CampaignReferralBudgetEntity;
import com.hyrrapp.modules.referral.recovery.enums.RecoveryExecutionStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "campaign_budget_recoveries",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_cbr_recovery_ref", columnNames = {"recovery_reference"}),
                @UniqueConstraint(name = "uk_cbr_recovery_idem", columnNames = {"idempotency_key"})
        },
        indexes = {
                @Index(name = "idx_cbr_recovery_comp", columnList = "company_id"),
                @Index(name = "idx_cbr_recovery_camp", columnList = "company_id, campaign_id"),
                @Index(name = "idx_cbr_recovery_status", columnList = "company_id, recovery_status"),
                @Index(name = "idx_cbr_recovery_created", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CampaignBudgetRecoveryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "recovery_reference", nullable = false, length = 64)
    private String recoveryReference;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "campaign_id", nullable = false)
    private Long campaignId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "budget_id", nullable = false)
    private CampaignReferralBudgetEntity budget;

    @Column(name = "currency", nullable = false, length = 10)
    private String currency;

    @Column(name = "recovered_amount", nullable = false, precision = 16, scale = 2)
    private BigDecimal recoveredAmount;

    @Column(name = "previous_allocated_budget", nullable = false, precision = 16, scale = 2)
    private BigDecimal previousAllocatedBudget;

    @Column(name = "new_allocated_budget", nullable = false, precision = 16, scale = 2)
    private BigDecimal newAllocatedBudget;

    @Column(name = "previous_company_available_balance", precision = 16, scale = 2)
    private BigDecimal previousCompanyAvailableBalance;

    @Column(name = "new_company_available_balance", precision = 16, scale = 2)
    private BigDecimal newCompanyAvailableBalance;

    @Enumerated(EnumType.STRING)
    @Column(name = "recovery_status", nullable = false, length = 32)
    @Builder.Default
    private RecoveryExecutionStatus recoveryStatus = RecoveryExecutionStatus.COMPLETED;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "reason_code", length = 64)
    private String reasonCode;

    @Column(name = "recovery_reason", columnDefinition = "TEXT")
    private String recoveryReason;

    @Column(name = "recovered_by_user_id")
    private Long recoveredByUserId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

