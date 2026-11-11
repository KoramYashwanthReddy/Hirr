package com.hyrrapp.modules.referral.distribution.entity;

import com.hyrrapp.modules.referral.distribution.enums.*;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "referral_commission_policies")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CommissionPolicyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_code", nullable = false, unique = true, length = 64)
    private String policyCode;

    @Column(name = "policy_name", nullable = false, length = 255)
    private String policyName;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    @Builder.Default
    private PolicyScope scope = PolicyScope.COMPANY_OVERRIDE;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "campaign_id")
    private Long campaignId;

    @Enumerated(EnumType.STRING)
    @Column(name = "policy_type", nullable = false, length = 32)
    @Builder.Default
    private PolicyType policyType = PolicyType.COMMISSION;

    @Enumerated(EnumType.STRING)
    @Column(name = "fee_calculation_type", nullable = false, length = 32)
    @Builder.Default
    private FeeCalculationType feeCalculationType = FeeCalculationType.PERCENTAGE;

    @Column(name = "rate_percentage", precision = 7, scale = 4)
    private BigDecimal ratePercentage;

    @Column(name = "fixed_amount", precision = 16, scale = 2)
    private BigDecimal fixedAmount;

    @Column(name = "min_fee_amount", precision = 16, scale = 2)
    private BigDecimal minFeeAmount;

    @Column(name = "max_fee_amount", precision = 16, scale = 2)
    private BigDecimal maxFeeAmount;

    @Column(name = "calculation_base", nullable = false, length = 32)
    @Builder.Default
    private String calculationBase = "GROSS_BOUNTY";

    @Enumerated(EnumType.STRING)
    @Column(name = "fee_bearing_party", nullable = false, length = 32)
    @Builder.Default
    private FeeBearingParty feeBearingParty = FeeBearingParty.DEDUCTED_FROM_GROSS;

    @Column(nullable = false, length = 3)
    @Builder.Default
    private String currency = "USD";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    @Builder.Default
    private CommissionPolicyStatus status = CommissionPolicyStatus.DRAFT;

    @Column(name = "current_version_number", nullable = false)
    @Builder.Default
    private Integer currentVersionNumber = 1;

    @Column(name = "effective_from")
    private LocalDateTime effectiveFrom;

    @Column(name = "effective_to")
    private LocalDateTime effectiveTo;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "activated_by_user_id")
    private Long activatedByUserId;

    @Column(name = "retired_at")
    private LocalDateTime retiredAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (updatedAt == null) updatedAt = LocalDateTime.now();
        if (currency == null) currency = "USD";
        if (currentVersionNumber == null) currentVersionNumber = 1;
        if (status == null) status = CommissionPolicyStatus.DRAFT;
        if (scope == null) scope = PolicyScope.COMPANY_OVERRIDE;
        if (policyType == null) policyType = PolicyType.COMMISSION;
        if (feeCalculationType == null) feeCalculationType = FeeCalculationType.PERCENTAGE;
        if (calculationBase == null) calculationBase = "GROSS_BOUNTY";
        if (feeBearingParty == null) feeBearingParty = FeeBearingParty.DEDUCTED_FROM_GROSS;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}

