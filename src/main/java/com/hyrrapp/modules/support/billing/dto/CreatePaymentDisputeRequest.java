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
public class CreatePaymentDisputeRequest {

    @NotNull(message = "Transaction ID is required")
    private Long transactionId;

    private Long billingCaseId;

    private Long refundRequestId;

    @NotBlank(message = "Category is required")
    private String category;

    @Builder.Default
    private String priority = "MEDIUM";

    @NotBlank(message = "Customer statement is required")
    private String customerStatement;

    @NotNull(message = "Disputed amount is required")
    @DecimalMin(value = "0.01", message = "Disputed amount must be at least 0.01")
    private BigDecimal disputedAmount;

    @Builder.Default
    private String currency = "USD";
}
