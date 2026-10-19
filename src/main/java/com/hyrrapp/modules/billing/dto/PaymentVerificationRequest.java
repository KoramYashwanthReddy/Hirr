package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentVerificationRequest {

    @NotBlank(message = "providerOrderId is required")
    private String providerOrderId;

    @NotBlank(message = "providerPaymentId is required")
    private String providerPaymentId;

    @NotBlank(message = "providerSignature is required")
    private String providerSignature;

    private PaymentProviderType provider;
}
