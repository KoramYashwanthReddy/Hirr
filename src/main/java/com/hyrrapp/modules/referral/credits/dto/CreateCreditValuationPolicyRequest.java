package com.hyrrapp.modules.referral.credits.dto;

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
public class CreateCreditValuationPolicyRequest {

    @NotBlank(message = "Valuation code is required")
    private String valuationCode;

    @NotBlank(message = "Valuation name is required")
    private String valuationName;

    private String creditDenomination;
    private Integer decimalScale;
    private Integer defaultReservationTtlMinutes;
    private Boolean honorReservedQuoteOnPriceChange;
    private Boolean allowCompanyPricingOverrides;
    private BigDecimal maxSingleRedemptionCredits;
    private Boolean activateImmediately;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
    private String description;
    private String idempotencyKey;
}

