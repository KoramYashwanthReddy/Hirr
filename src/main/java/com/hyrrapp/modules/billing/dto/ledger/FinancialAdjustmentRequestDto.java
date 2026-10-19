package com.hyrrapp.modules.billing.dto.ledger;

import com.hyrrapp.modules.billing.entity.FinancialAdjustmentType;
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
public class FinancialAdjustmentRequestDto {

    @NotNull(message = "billingAccountId is required")
    private Long billingAccountId;

    @NotNull(message = "adjustmentType is required")
    private FinancialAdjustmentType adjustmentType;

    @NotNull(message = "amount is required")
    @DecimalMin(value = "0.01", message = "amount must be greater than zero")
    private BigDecimal amount;

    @Builder.Default
    private String currency = "INR";

    @NotBlank(message = "reason is required")
    private String reason;
}
