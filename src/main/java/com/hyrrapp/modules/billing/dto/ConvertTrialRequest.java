package com.hyrrapp.modules.billing.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConvertTrialRequest {

    @NotNull(message = "Subscription ID is required")
    private Long subscriptionId;

    private String providerPaymentId;

    private String providerOrderId;

    private String providerSignature;

    @Builder.Default
    private String paymentMethod = "CARD";
}
