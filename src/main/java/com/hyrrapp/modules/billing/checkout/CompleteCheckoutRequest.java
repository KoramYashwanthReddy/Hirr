package com.hyrrapp.modules.billing.checkout;

import com.fasterxml.jackson.annotation.JsonProperty;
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

    @JsonProperty("verifyProviderStatus")
    @Builder.Default
    private Boolean verifyProviderStatus = Boolean.FALSE;

    public boolean isVerifyProviderStatus() {
        return Boolean.TRUE.equals(verifyProviderStatus);
    }
}
