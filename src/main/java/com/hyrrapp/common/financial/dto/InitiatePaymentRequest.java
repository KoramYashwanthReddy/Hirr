package com.hyrrapp.common.financial.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InitiatePaymentRequest {

    @NotBlank(message = "businessOperationId is required")
    private String businessOperationId;

    private String subscriptionReference;

    private String planCode;

    private BigDecimal amount;

    @Builder.Default
    private String currency = "INR";

    @Builder.Default
    private String provider = "RAZORPAY";

    @NotBlank(message = "idempotencyKey is required")
    private String idempotencyKey;

    private Long userId;

    private Long companyId;

    private Map<String, Object> metadata;
}

