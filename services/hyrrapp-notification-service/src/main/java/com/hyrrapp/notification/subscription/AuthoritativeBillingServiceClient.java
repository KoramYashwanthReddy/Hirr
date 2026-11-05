package com.hyrrapp.notification.subscription;

import com.hyrrapp.notification.enforcement.CompanyEntitlementDto;

import java.util.Optional;

/**
 * Module 29: Client Contract for Querying Authoritative Subscription State from Billing Domain.
 */
public interface AuthoritativeBillingServiceClient {

    Optional<AuthoritativeSubscriptionDto> fetchSubscriptionStatus(Long companyId);

    Optional<CompanyEntitlementDto> fetchEntitlements(Long companyId);
}

