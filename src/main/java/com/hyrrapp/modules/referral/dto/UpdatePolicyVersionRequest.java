package com.hyrrapp.modules.referral.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdatePolicyVersionRequest {

    @Size(max = 255, message = "Policy name must not exceed 255 characters")
    private String policyName;

    private String description;

    @Min(value = 0, message = "Cooling off period days must be non-negative")
    private Integer coolingOffPeriodDays;

    @Min(value = 1, message = "Attribution window days must be at least 1")
    private Integer attributionWindowDays;

    @Min(value = 0, message = "Probation period days must be non-negative")
    private Integer probationPeriodDays;

    private Boolean requireCampaignApproval;
    private Boolean enforceSeparationOfDuties;
    private Boolean allowExternalSourcers;
    private Boolean requireEmailDomainMatch;

    @Min(value = 0, message = "Max annual bounty payout must be non-negative")
    private BigDecimal maxAnnualBountyPayout;

    @Min(value = 1, message = "Max campaign duration days must be at least 1")
    private Integer maxCampaignDurationDays;

    private Boolean requireJobAssociation;

    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
}

