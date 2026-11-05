package com.hyrrapp.billing.gateway;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProviderCheckoutRequest {
    private Long companyId;
    private String planCode;
    private int amountInr;
    private String billingCycle;
    private String currency;
    private String successUrl;
    private String cancelUrl;
    private String customerEmail;
    private Map<String, String> metadata;
}

