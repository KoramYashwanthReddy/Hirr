package com.hyrrapp.notification.enforcement;

import java.util.Optional;

/**
 * Module 28: Client Interface for Resolving Authoritative Subscription Entitlements.
 * Notification service consumes approved entitlement information from the Billing domain
 * without creating a competing subscription database or modifying billing state.
 */
public interface SubscriptionEntitlementClient {

    Optional<CompanyEntitlementDto> resolveCompanyEntitlements(Long companyId);

    void invalidateCache(Long companyId);

    void cacheEntitlements(CompanyEntitlementDto entitlementDto);
}

