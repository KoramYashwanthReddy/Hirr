package com.hyrrapp.modules.referral.credits.entity;

import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "hirr_credit_reward_policies",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_hirr_cred_rew_pol_ref", columnNames = {"policy_reference"}),
                @UniqueConstraint(name = "uk_hirr_cred_rew_pol_idem", columnNames = {"idempotency_key"}),
                @UniqueConstraint(name = "uk_hirr_cred_rew_pol_ver", columnNames = {"company_id", "policy_code", "policy_version"})
        },
        indexes = {
                @Index(name = "idx_hirr_cred_rew_pol_comp_camp", columnList = "company_id, campaign_id, status"),
                @Index(name = "idx_hirr_cred_rew_pol_job", columnList = "company_id, job_id, status"),
                @Index(name = "idx_hirr_cred_rew_pol_eff", columnList = "company_id, status, effective_from, effective_to")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HirrCreditRewardPolicyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_reference", nullable = false, length = 64)
    private String policyReference;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "campaign_id")
    private Long campaignId;

    @Column(name = "job_id")
    private Long jobId;

    @Column(name = "policy_code", nullable = false, length = 64)
    private String policyCode;

    @Column(name = "policy_name", nullable = false, length = 255)
    private String policyName;

    @Column(name = "policy_version", nullable = false)
    @Builder.Default
    private Integer policyVersion = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "reward_unit_type", nullable = false, length = 32)
    @Builder.Default
    private RewardUnitType rewardUnitType = RewardUnitType.HIRR_CREDITS;

    @Enumerated(EnumType.STRING)
    @Column(name = "reward_structure_type", nullable = false, length = 48)
    @Builder.Default
    private CreditRewardStructureType rewardStructureType = CreditRewardStructureType.FIXED_CREDITS;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_account_type", nullable = false, length = 48)
    @Builder.Default
    private HirrCreditAccountType targetAccountType = HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT;

    @Column(name = "base_credit_quantity", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal baseCreditQuantity = BigDecimal.ZERO;

    @Column(name = "interview_micro_credit_quantity", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal interviewMicroCreditQuantity = BigDecimal.ZERO;

    @Column(name = "hiring_credit_quantity", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal hiringCreditQuantity = BigDecimal.ZERO;

    @Column(name = "max_credit_cap", precision = 16, scale = 2)
    private BigDecimal maxCreditCap;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_milestone", nullable = false, length = 64)
    @Builder.Default
    private RewardMilestone targetMilestone = RewardMilestone.CANDIDATE_HIRED;

    @Column(name = "retention_days", nullable = false)
    @Builder.Default
    private Integer retentionDays = 90;

    @Enumerated(EnumType.STRING)
    @Column(name = "expiration_policy_type", nullable = false, length = 48)
    @Builder.Default
    private CreditExpirationPolicyType expirationPolicyType = CreditExpirationPolicyType.DAYS_FROM_AVAILABILITY;

    @Column(name = "expiration_days", nullable = false)
    @Builder.Default
    private Integer expirationDays = 365;

    @Column(name = "allow_negative_balance_on_reversal", nullable = false)
    @Builder.Default
    private Boolean allowNegativeBalanceOnReversal = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private CreditPolicyStatus status = CreditPolicyStatus.DRAFT;

    @Column(name = "effective_from", nullable = false)
    private LocalDateTime effectiveFrom;

    @Column(name = "effective_to")
    private LocalDateTime effectiveTo;

    @Column(name = "conditions_json", columnDefinition = "TEXT")
    private String conditionsJson;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "updated_by_user_id")
    private Long updatedByUserId;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onPrePersist() {
        if (this.effectiveFrom == null) {
            this.effectiveFrom = LocalDateTime.now();
        }
        if (this.policyVersion == null) {
            this.policyVersion = 1;
        }
        if (this.rewardUnitType == null) {
            this.rewardUnitType = RewardUnitType.HIRR_CREDITS;
        }
        if (this.rewardStructureType == null) {
            this.rewardStructureType = CreditRewardStructureType.FIXED_CREDITS;
        }
        if (this.targetAccountType == null) {
            this.targetAccountType = HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT;
        }
        if (this.baseCreditQuantity == null) {
            this.baseCreditQuantity = BigDecimal.ZERO;
        }
        if (this.interviewMicroCreditQuantity == null) {
            this.interviewMicroCreditQuantity = BigDecimal.ZERO;
        }
        if (this.hiringCreditQuantity == null) {
            this.hiringCreditQuantity = BigDecimal.ZERO;
        }
        if (this.retentionDays == null) {
            this.retentionDays = 90;
        }
        if (this.expirationDays == null) {
            this.expirationDays = 365;
        }
        if (this.allowNegativeBalanceOnReversal == null) {
            this.allowNegativeBalanceOnReversal = false;
        }
        if (this.status == null) {
            this.status = CreditPolicyStatus.DRAFT;
        }
    }
}

