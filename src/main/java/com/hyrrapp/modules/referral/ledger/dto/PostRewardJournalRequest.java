package com.hyrrapp.modules.referral.ledger.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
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
public class PostRewardJournalRequest {

    @NotNull(message = "Company ID is required")
    private Long companyId;

    @NotBlank(message = "Reward obligation reference is required")
    private String rewardObligationReference;

    @NotBlank(message = "Tax classification reference is required")
    private String classificationReference;

    @NotNull(message = "Gross reward amount is required")
    @DecimalMin(value = "0.01", message = "Gross amount must be at least 0.01")
    private BigDecimal grossRewardAmount;

    @Builder.Default
    private BigDecimal platformCommissionAmount = BigDecimal.ZERO;

    @Builder.Default
    private BigDecimal withholdingTaxAmount = BigDecimal.ZERO;

    @NotNull(message = "Net payable reward amount is required")
    @DecimalMin(value = "0.00", message = "Net payable cannot be negative")
    private BigDecimal netPayableRewardAmount;

    @NotBlank(message = "Currency is required")
    private String currency;

    private Long recipientUserId;

    private String description;
}

