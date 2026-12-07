package com.hyrrapp.modules.billing.checkout;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompleteCheckoutRequest {

    @NotBlank(message = "Provider order ID is required")
    @Size(max = 150, message = "Provider order ID must not exceed 150 characters")
    @Pattern(regexp = "^[A-Za-z0-9_:-]+$", message = "Provider order ID contains unsupported characters")
    private String providerOrderId;

    @NotBlank(message = "Provider payment ID is required")
    @Size(max = 150, message = "Provider payment ID must not exceed 150 characters")
    @Pattern(regexp = "^[A-Za-z0-9_:-]+$", message = "Provider payment ID contains unsupported characters")
    private String providerPaymentId;

    @NotBlank(message = "Provider signature is required")
    @Size(max = 512, message = "Provider signature must not exceed 512 characters")
    @Pattern(regexp = "^[A-Za-z0-9+/=_-]+$", message = "Provider signature contains unsupported characters")
    private String providerSignature;

    @JsonProperty("verifyProviderStatus")
    @Builder.Default
    private Boolean verifyProviderStatus = Boolean.TRUE;

    public boolean isVerifyProviderStatus() {
        return Boolean.TRUE.equals(verifyProviderStatus);
    }
}
