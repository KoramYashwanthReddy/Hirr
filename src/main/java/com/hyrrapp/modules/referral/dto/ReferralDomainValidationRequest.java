package com.hyrrapp.modules.referral.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralDomainValidationRequest {

    @NotNull(message = "Referrer user ID is required")
    private Long referrerUserId;

    private Long candidateUserId;

    private String candidateEmail;

    private String candidatePhone;

    @NotNull(message = "Company ID is required")
    private Long companyId;

    private Long tenantContextCompanyId;

    @NotNull(message = "Job ID is required")
    private Long jobId;

    private Boolean isJobActive;

    private Boolean isCampaignActive;

    private BigDecimal bountyAmount;

    private String currency;

    private Boolean isExistingActiveCandidate;

    private Boolean isHired;

    private Boolean isRetentionPeriodMet;

    private Boolean hasEarlyResigned;
}

