package com.hyrrapp.modules.referral.distribution.entity;

import com.hyrrapp.modules.referral.distribution.enums.*;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "referral_commission_policy_versions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CommissionPolicyVersionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "policy_id", nullable = false)
    private CommissionPolicyEntity policy;

    @Column(name = "policy_code", nullable = false, length = 64)
    private String policyCode;

    @Column(name = "version_number", nullable = false)
    private Integer versionNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private PolicyScope scope;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "campaign_id")
    private Long campaignId;

    @Enumerated(EnumType.STRING)
    @Column(name = "policy_type", nullable = false, length = 32)
    private PolicyType policyType;

    @Enumerated(EnumType.STRING)
    @Column(name = "fee_calculation_type", nullable = false, length = 32)
    private FeeCalculationType feeCalculationType;

    @Column(name = "rate_percentage", precision = 7, scale = 4)
    private BigDecimal ratePercentage;

    @Column(name = "fixed_amount", precision = 16, scale = 2)
    private BigDecimal fixedAmount;

    @Column(name = "min_fee_amount", precision = 16, scale = 2)
    private BigDecimal minFeeAmount;

    @Column(name = "max_fee_amount", precision = 16, scale = 2)
    private BigDecimal maxFeeAmount;

    @Column(name = "calculation_base", nullable = false, length = 32)
    private String calculationBase;

    @Enumerated(EnumType.STRING)
    @Column(name = "fee_bearing_party", nullable = false, length = 32)
    private FeeBearingParty feeBearingParty;

    @Column(nullable = false, length = 3)
    @Builder.Default
    private String currency = "USD";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private CommissionPolicyStatus status;

    @Column(name = "effective_from")
    private LocalDateTime effectiveFrom;

    @Column(name = "effective_to")
    private LocalDateTime effectiveTo;

    @Column(name = "published_by_user_id")
    private Long publishedByUserId;

    @Column(name = "change_log", columnDefinition = "TEXT")
    private String changeLog;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (currency == null) currency = "USD";
    }
}

