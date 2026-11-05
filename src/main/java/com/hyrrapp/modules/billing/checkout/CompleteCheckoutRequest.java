package com.hyrrapp.modules.billing.checkout;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompleteCheckoutRequest {

    @NotBlank(message = "Provider order ID is required")
    private String providerOrderId;

    @NotBlank(message = "Provider payment ID is required")
    private String providerPaymentId;

    @NotBlank(message = "Provider signature is required")
    private String providerSignature;

    @Builder.Default
    private boolean verifyProviderStatus = false;
}
