package com.hyrrapp.modules.referral.superadmin.policy.dto;

import com.hyrrapp.modules.referral.superadmin.policy.model.GlobalPolicyCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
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
public class CreateGlobalPolicyRequest {

    @NotBlank(message = "Policy key is required")
    @Pattern(regexp = "^[A-Z0-9_]{3,64}$", message = "Policy key must be uppercase alphanumeric with underscores (3-64 chars)")
    private String policyKey;

    @NotBlank(message = "Policy name is required")
    private String name;

    @NotNull(message = "Policy category is required")
    private GlobalPolicyCategory category;

    private String description;

    private String changeRationale;

    // Eligibility controls
    @Builder.Default
    private Integer coolingOffPeriodDays = 180;
    @Builder.Default
    private Integer attributionWindowDays = 90;
    @Builder.Default
    private Integer probationPeriodDays = 90;
    @Builder.Default
    private Boolean allowExternalSourcers = false;
    @Builder.Default
    private Boolean requireEmailDomainMatch = true;
    @Builder.Default
    private String attributionModel = "FIRST_TOUCH";
    @Builder.Default
    private Integer maxCampaignDurationDays = 365;
    @Builder.Default
    private Boolean requireJobAssociation = true;

    // Hirr Credits Reward Quantities (HC)
    @Builder.Default
    private BigDecimal baseRewardCredits = BigDecimal.ZERO;
    @Builder.Default
    private BigDecimal interviewMicroCredits = BigDecimal.ZERO;
    @Builder.Default
    private BigDecimal hiringMilestoneCredits = BigDecimal.ZERO;
    private BigDecimal maxCreditCap;

    // Maturation & Expiration
    @Builder.Default
    private Integer retentionDays = 90;
    @Builder.Default
    private Integer expirationDays = 365;
    @Builder.Default
    private String expirationPolicyType = "DAYS_FROM_AVAILABILITY";

    // Effective Window
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveUntil;
}

