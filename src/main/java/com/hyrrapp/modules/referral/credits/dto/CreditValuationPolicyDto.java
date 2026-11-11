package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.CreditPolicyStatus;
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
public class CreditValuationPolicyDto {
    private Long id;
    private String valuationReference;
    private String valuationCode;
    private Integer valuationVersion;
    private String valuationName;
    private String creditDenomination;
    private Integer decimalScale;
    private Boolean monetaryEquivalenceForbidden;
    private Boolean cashWithdrawalForbidden;
    private Integer defaultReservationTtlMinutes;
    private Boolean honorReservedQuoteOnPriceChange;
    private Boolean allowCompanyPricingOverrides;
    private BigDecimal maxSingleRedemptionCredits;
    private CreditPolicyStatus status;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
    private String description;
    private String idempotencyKey;
    private Long publishedByUserId;
    private LocalDateTime publishedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

