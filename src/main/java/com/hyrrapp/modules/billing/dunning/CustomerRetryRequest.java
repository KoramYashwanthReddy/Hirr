package com.hyrrapp.modules.billing.dunning;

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
    private String paymentMethodToken;
    private String mandateId;
}
