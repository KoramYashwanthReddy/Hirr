package com.hyrrapp.modules.support.billing.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateRefundInquiryRequest {

    private Long transactionId;

    private String transactionNo;

    @NotNull(message = "Requested amount is required")
    @DecimalMin(value = "0.01", message = "Requested amount must be greater than zero")
    private BigDecimal requestedAmount;

    private String currency;

    @NotBlank(message = "Refund reason is required")
    private String refundReason;

    private String customerJustification;

    private Boolean eligibilityCheckPassed;

    private String eligibilityNotes;
}

