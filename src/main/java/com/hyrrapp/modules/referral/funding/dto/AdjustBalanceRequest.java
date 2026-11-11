package com.hyrrapp.modules.referral.funding.dto;

import com.hyrrapp.modules.referral.funding.enums.FundingTransactionType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdjustBalanceRequest {

    @NotNull(message = "Adjustment type is required")
    private FundingTransactionType adjustmentType; // ADJUSTMENT, REVERSAL, REFUND

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
    private BigDecimal amount;

    @NotBlank(message = "Reason for adjustment is mandatory for audit logging")
    private String reason;

    private String currency;
}

