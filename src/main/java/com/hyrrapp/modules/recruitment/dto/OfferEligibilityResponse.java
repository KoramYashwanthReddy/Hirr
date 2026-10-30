package com.hyrrapp.modules.recruitment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Module 25 contract: Exposes verified hiring decision metadata to downstream offer generation.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OfferEligibilityResponse {

    private Long applicationId;
    private Long companyId;
    private Long candidateId;
    private String candidateName;
    private String candidateEmail;
    private Long jobId;
    private String jobTitle;
    private Long decisionId;
    private String decisionStatus;
    private Boolean isEligibleForOffer;
    private BigDecimal recommendedSalary;
    private String recommendedCurrency;
    private String recommendedTitle;
    private Long decisionMakerId;
    private String decisionMakerName;
    private Long approverId;
    private String approverName;
    private LocalDateTime approvedAt;
    private List<String> ineligibilityReasons;
}

