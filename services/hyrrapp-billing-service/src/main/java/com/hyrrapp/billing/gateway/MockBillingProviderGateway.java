package com.hyrrapp.billing.gateway;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Component
@ConditionalOnProperty(name = "hyrrapp.billing.provider", havingValue = "MOCK", matchIfMissing = true)
public class MockBillingProviderGateway implements BillingProviderGateway {

    @Override
    public String getProviderName() {
        return "MOCK";
    }

    @Override
    public ProviderCheckoutResponse createCheckoutSession(ProviderCheckoutRequest request) {
        String sessionId = "mock_sess_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        String subId = "mock_sub_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        String custId = "mock_cust_" + (request.getCompanyId() != null ? request.getCompanyId() : "anon");

        log.info("[MockBillingGateway] Created checkout session: session={}, sub={}, cust={}, plan={}, amount=₹{}",
                sessionId, subId, custId, request.getPlanCode(), request.getAmountInr());

        return ProviderCheckoutResponse.builder()
                .sessionId(sessionId)
                .checkoutUrl("https://checkout.hyrrapp.com/pay/" + sessionId)
                .providerSubscriptionId(subId)
                .providerCustomerId(custId)
                .providerName(getProviderName())
                .build();
    }

    @Override
    public ProviderSubscriptionResponse cancelSubscription(String providerSubscriptionId, boolean atPeriodEnd) {
        log.info("[MockBillingGateway] Cancelled subscription {}: atPeriodEnd={}", providerSubscriptionId, atPeriodEnd);
        return ProviderSubscriptionResponse.builder()
                .providerSubscriptionId(providerSubscriptionId)
                .providerName(getProviderName())
                .status(atPeriodEnd ? "cancel_scheduled" : "cancelled")
                .cancelAtPeriodEnd(atPeriodEnd)
                .currentPeriodEnd(LocalDateTime.now().plusMonths(1))
                .build();
    }

    @Override
    public ProviderSubscriptionResponse fetchSubscriptionStatus(String providerSubscriptionId) {
        return ProviderSubscriptionResponse.builder()
                .providerSubscriptionId(providerSubscriptionId)
                .providerName(getProviderName())
                .status("active")
                .currentPeriodStart(LocalDateTime.now().minusDays(15))
                .currentPeriodEnd(LocalDateTime.now().plusDays(15))
                .cancelAtPeriodEnd(false)
                .build();
    }
}

