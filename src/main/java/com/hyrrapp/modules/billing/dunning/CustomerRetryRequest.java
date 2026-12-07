package com.hyrrapp.modules.billing.dunning;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerRetryRequest {

    /**
     * Optional updated payment method token or mandate ID if updated prior to retry.
     */
    @Size(max = 128, message = "Payment method token must not exceed 128 characters")
    @Pattern(regexp = "^[A-Za-z0-9_:-]*$", message = "Payment method token contains unsupported characters")
    private String paymentMethodToken;

    @Size(max = 128, message = "Mandate ID must not exceed 128 characters")
    @Pattern(regexp = "^[A-Za-z0-9_:-]*$", message = "Mandate ID contains unsupported characters")
    private String mandateId;
}
