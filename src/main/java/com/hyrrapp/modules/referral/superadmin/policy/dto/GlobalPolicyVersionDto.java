package com.hyrrapp.modules.referral.superadmin.policy.dto;

import com.hyrrapp.modules.referral.superadmin.policy.model.GlobalPolicyStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GlobalPolicyVersionDto {
    private Long id;
    private String policyKey;
    private Integer versionNumber;
    private GlobalPolicyStatus status;
    private String changeRationale;

    // Eligibility & Attribution
    private Integer coolingOffPeriodDays;
    private Integer attributionWindowDays;
    private Integer probationPeriodDays;
    private Boolean allowExternalSourcers;
    private Boolean requireEmailDomainMatch;
    private String attributionModel;
    private Integer maxCampaignDurationDays;
    private Boolean requireJobAssociation;

    // Hirr Credits Rewards (HC)
    private BigDecimal baseRewardCredits;
    private BigDecimal interviewMicroCredits;
    private BigDecimal hiringMilestoneCredits;
    private BigDecimal maxCreditCap;
    @Builder.Default
    private String currencyUnit = "HC";

    // Maturation & Expiration
    private Integer retentionDays;
    private Integer expirationDays;
    private String expirationPolicyType;

    // Effective Window
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveUntil;

    // Metadata
    private Long publishedByUserId;
    private LocalDateTime publishedAt;
    private Long retiredByUserId;
    private LocalDateTime retiredAt;
    private String versionChecksum;
    private Long concurrencyVersion;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

