package com.hyrrapp.modules.referral.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreatePolicyVersionRequest {

    @NotBlank(message = "Policy code is mandatory")
    @Size(max = 64, message = "Policy code must not exceed 64 characters")
    private String policyCode;

    @NotBlank(message = "Policy name is mandatory")
    @Size(max = 255, message = "Policy name must not exceed 255 characters")
    private String policyName;

    private String description;

    @Min(value = 0, message = "Cooling off period days must be non-negative")
    @Builder.Default
    private Integer coolingOffPeriodDays = 180;

    @Min(value = 1, message = "Attribution window days must be at least 1")
    @Builder.Default
    private Integer attributionWindowDays = 90;

    @Min(value = 0, message = "Probation period days must be non-negative")
    @Builder.Default
    private Integer probationPeriodDays = 90;

    @Builder.Default
    private Boolean requireCampaignApproval = true;

    @Builder.Default
    private Boolean enforceSeparationOfDuties = true;

    @Builder.Default
    private Boolean allowExternalSourcers = false;

    @Builder.Default
    private Boolean requireEmailDomainMatch = true;

    @Min(value = 0, message = "Max annual bounty payout must be non-negative")
    private BigDecimal maxAnnualBountyPayout;

    @Min(value = 1, message = "Max campaign duration days must be at least 1")
    @Builder.Default
    private Integer maxCampaignDurationDays = 365;

    @Builder.Default
    private Boolean requireJobAssociation = true;

    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
}

