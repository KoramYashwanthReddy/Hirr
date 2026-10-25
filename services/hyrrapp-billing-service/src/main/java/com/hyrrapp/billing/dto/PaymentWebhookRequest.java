package com.hyrrapp.billing.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentWebhookRequest {

    @NotBlank
    private String transactionId;

    @NotNull
    private Long companyId;

    @NotNull
    private Integer amountInr;

    @NotBlank
    private String gatewayProvider;

    @NotBlank
    private String idempotencyKey;

    @NotBlank
    private String planCode;
}
