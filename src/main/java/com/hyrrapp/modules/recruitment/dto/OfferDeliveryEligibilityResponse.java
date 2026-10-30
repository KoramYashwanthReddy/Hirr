package com.hyrrapp.modules.recruitment.dto;

import com.hyrrapp.modules.recruitment.enums.OfferStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Module 26 contract: Authoritatively verifies whether an offer is eligible for delivery to the candidate.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OfferDeliveryEligibilityResponse {

    private Long offerId;
    private Long applicationId;
    private Long jobId;
    private Long candidateId;
    private OfferStatus status;
    private Boolean isEligibleForDelivery;
    private BigDecimal baseSalary;
    private String currency;
    private LocalDateTime expirationDate;
    private Long offerLetterDocumentId;
    private LocalDateTime approvedAt;
    private String approverName;
    private List<String> ineligibilityReasons;

    public boolean isEligibleForDelivery() {
        return Boolean.TRUE.equals(isEligibleForDelivery);
    }
}

