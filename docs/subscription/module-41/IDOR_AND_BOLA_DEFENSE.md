# Module 41: IDOR & BOLA Defense Specification

## 1. Threat Model & Vulnerability Taxonomy

Insecure Direct Object Reference (IDOR) and Broken Object Level Authorization (BOLA - OWASP API Security Top 10 API1:2023) occur when an API endpoint uses client-supplied identifiers to access objects without validating that the authenticated caller has legitimate ownership or permissions over those specific objects.

### Specific Vulnerability Scenarios Identified & Remediated:

1. **Vulnerability 1 — Quota Reservation Release BOLA (`CustomerQuotaController.releaseReservation`)**:
   - **Vulnerable Condition**: The endpoint `POST /api/v1/billing/quotas/release` accepted `@RequestParam("billingAccountId") Long billingAccountId` and `@RequestParam("reservationKey") String reservationKey` without requiring `Authentication auth` or checking that the caller owned the account.
   - **Exploit Scenario**: An attacker with a valid account could issue releases for other tenants' reserved quota slots, disrupting competitor jobs and parses.
   - **Remediation**: Added `Authentication auth` parameter and injected `SubscriptionAuthorizationService.assertCanAccessQuota(auth, billingAccountId, "RELEASE_QUOTA_RESERVATION")`, failing closed with `TenantAccessViolationException` and logging `DENIED_IDOR_ATTEMPT`.

2. **Vulnerability 2 — Financial Credit Balance & History IDOR (`CreditCustomerController.resolveBillingAccountId`)**:
   - **Vulnerable Condition**: `resolveBillingAccountId` returned `billingAccountId` immediately if supplied as a query parameter without calling `billingOwnershipGuard.assertCanAccessBillingAccount(auth, billingAccountId)`.
   - **Exploit Scenario**: Any authenticated user calling `GET /api/v1/billing/customer/credits/balance?billingAccountId=XYZ` could read the exact financial balance, lifetime credits, and immutable ledger adjustments of another organization or user.
   - **Remediation**: Added explicit `billingOwnershipGuard.assertCanAccessBillingAccount(auth, billingAccountId)` validation before returning any client-supplied ID.

3. **Vulnerability 3 — Metered Usage Summary IDOR (`UsageAggregationServiceImpl.getTenantUsageSummary`)**:
   - **Vulnerable Condition**: `getTenantUsageSummary` resolved `billingAccountId` when `companyId` was null without verifying individual ownership.
   - **Exploit Scenario**: An attacker querying `GET /api/v1/billing/usage?billingAccountId=XYZ` could spy on real-time candidate evaluations, job postings, and API consumption numbers.
   - **Remediation**: Enforced `billingOwnershipGuard.assertCanAccessBillingAccount(auth, resolvedAccountId)` on all resolution paths.

---

## 2. Invariant Object-Level Authorization Checks

### Subscription Verification Invariant
```java
if (subscription.getCompanyId() != null) {
    CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(subscription.getCompanyId(), actor.getId())
            .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
            .orElseThrow(() -> new TenantAccessViolationException("Access denied: You are not an active member of this company"));

    if (member.getRole() != CompanyRole.COMPANY_OWNER && member.getRole() != CompanyRole.COMPANY_ADMIN) {
        throw new TenantAccessViolationException("Access denied: Only Company Owners or Admins can view company subscriptions");
    }
} else if (subscription.getUserId() != null) {
    if (!Objects.equals(actor.getId(), subscription.getUserId())) {
        throw new TenantAccessViolationException("Access denied: You do not own this subscription");
    }
}
```

### Invoice Verification Invariant
```java
if (invoice.getCompanyId() != null) {
    CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(invoice.getCompanyId(), actor.getId())
            .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
            .orElseThrow(() -> new TenantAccessViolationException("Access denied: You are not an active member of this company"));
    // check role or delegated BILLING_INVOICE_VIEW permission
} else if (invoice.getUserId() != null) {
    if (!Objects.equals(actor.getId(), invoice.getUserId())) {
        throw new TenantAccessViolationException("Access denied: You do not own this invoice");
    }
}
```

---

## 3. Defense against Mass-Assignment & Parameter Tampering

1. **Request DTO Hardening**: Protected lifecycle fields (`status`, `ownerUserId`, `billingAccountId`, `trialEndsAt`, `nextBillingDate`, `balance`) are never bound directly from request bodies.
2. **Server-Side Identity Binding**: Operations like checkout creation bind `userId` or `companyId` strictly from the authenticated principal resolved from Spring Security context.
3. **Immutability of Invoices & Ledgers**: Invoices and financial ledger entries are write-once, append-only, and cannot be updated via customer or public REST endpoints.
