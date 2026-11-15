package com.hyrrapp.modules.support.billing.dto;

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
public class CreateSupportRefundRequest {

    @NotNull(message = "Transaction ID is required")
    private Long transactionId;

    private Long billingCaseId;

    @NotBlank(message = "Category is required")
    private String category;

    @NotNull(message = "Requested amount is required")
    @DecimalMin(value = "0.01", message = "Requested amount must be at least 0.01")
    private BigDecimal requestedAmount;

    private String customerReason;

    private String internalNotes;
}
