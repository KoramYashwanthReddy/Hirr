package com.hyrrapp.modules.referral.superadmin.policy.dto;

import jakarta.validation.constraints.NotBlank;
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
public class UpdatePolicyDraftRequest {

    @NotBlank(message = "Change rationale is required for audit tracking")
    private String changeRationale;

    private String name;
    private String description;

    // Eligibility controls
    private Integer coolingOffPeriodDays;
    private Integer attributionWindowDays;
    private Integer probationPeriodDays;
    private Boolean allowExternalSourcers;
    private Boolean requireEmailDomainMatch;
    private String attributionModel;
    private Integer maxCampaignDurationDays;
    private Boolean requireJobAssociation;

    // Hirr Credits Reward Quantities (HC)
    private BigDecimal baseRewardCredits;
    private BigDecimal interviewMicroCredits;
    private BigDecimal hiringMilestoneCredits;
    private BigDecimal maxCreditCap;

    // Maturation & Expiration
    private Integer retentionDays;
    private Integer expirationDays;
    private String expirationPolicyType;

    // Effective Window
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveUntil;
}

