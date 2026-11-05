package com.hyrrapp.billing.gateway;

public interface BillingProviderGateway {

    String getProviderName();

    ProviderCheckoutResponse createCheckoutSession(ProviderCheckoutRequest request);

    ProviderSubscriptionResponse cancelSubscription(String providerSubscriptionId, boolean atPeriodEnd);

    ProviderSubscriptionResponse fetchSubscriptionStatus(String providerSubscriptionId);
}

