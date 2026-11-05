package com.hyrrapp.billing.gateway;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProviderCheckoutResponse {
    private String sessionId;
    private String checkoutUrl;
    private String providerSubscriptionId;
    private String providerCustomerId;
    private String providerName;
}

