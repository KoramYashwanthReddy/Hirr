# Notification Entitlement Enforcement Architecture

## 1. Overview & Service Ownership Boundaries

In an enterprise microservices architecture, monetization rules, subscription plans, quotas, and payment statuses belong exclusively to the **Billing Domain** (`hyrrapp-billing-service`). The **Notification Domain** (`hyrrapp-notification-service`) consumes validated entitlement contracts and enforces operational and usage limits at backend business boundaries.

```
+-----------------------------------+             +----------------------------------+
|      Billing Microservice         |             |    Notification Microservice     |
|   (Authoritative Domain Owner)    |             |      (Consumer & Enforcer)       |
+-----------------------------------+             +----------------------------------+
|  Subscription Plans & Quotas      |  Contract   |  Notification Feature Catalog    |
|  Company Subscription Status      | ==========> |  Entitlement Enforcer Boundary   |
|  /internal/billing/entitlements   |   Metadata  |  Usage Accounting & Reservations |
+-----------------------------------+             +----------------------------------+
```

### Critical Architectural Invariants:
1. **Zero Database Trespassing:** The notification service never queries or writes to billing tables (`subscription_plans`, `company_subscriptions`, `usage_metrics`).
2. **Untrusted Client Inputs:** Client-supplied subscription tiers, plan IDs, or quota counters provided in HTTP headers or request bodies are strictly ignored.
3. **Fail-Closed on Outage:** If the authoritative billing service is unreachable and no valid cached entitlement exists, access to commercial features is denied with `ENTITLEMENT_STATE_UNAVAILABLE`.
4. **Mandatory Security Exemption:** System security alerts (`AUTH_ACCOUNT_SECURITY`, `AUTH_PASSWORD_RESET`) strictly bypass commercial entitlement and billing checks.

---

## 2. Enforcement Decision Pipeline

When a notification, email, or webhook is requested, the `NotificationEntitlementEnforcer` evaluates the request through the following deterministic pipeline:

```
Request (featureId, tenantId, userId, idempotencyKey)
   |
   +---> 1. Canonical Feature Lookup (Module 27 Catalog)
   |        |-- Unknown Feature -> DENIED [FEATURE_NOT_ENTITLED]
   |
   +---> 2. Mandatory Security Check
   |        |-- Is Mandatory Security? -> ALLOWED [MANDATORY_SECURITY_BYPASS]
   |
   +---> 3. Tenant Context Validation
   |        |-- Request Tenant != Security Context Tenant -> DENIED [TENANT_CONTEXT_INVALID]
   |
   +---> 4. Rate Limiting Check (NotificationRateLimiter)
   |        |-- Rate Exceeded -> DENIED [RATE_LIMIT_EXCEEDED (HTTP 429)]
   |
   +---> 5. Feature Entitlement Dependency Check
   |        |-- No Entitlement Required -> ALLOWED [STANDARD]
   |
   +---> 6. Authoritative Subscription Verification (Billing Client)
   |        |-- Subscription Inactive -> DENIED [SUBSCRIPTION_INACTIVE]
   |        |-- Feature Not in Plan -> DENIED [FEATURE_NOT_ENTITLED]
   |
   +---> 7. Concurrency-Safe Usage Quota Reservation (PostgreSQL Atomic)
   |        |-- Quota Exhausted -> DENIED [USAGE_LIMIT_REACHED (HTTP 403)]
   |
   +---> ALLOWED with ReservationId
```

---

## 3. Decision Contract Model

All decisions return an auditable, typed `NotificationEntitlementDecision` carrying:
- `allowed`: Boolean outcome.
- `featureId`: Canonical feature enum.
- `companyId` / `userId`: Target security identities.
- `reasonCode`: Typed `EntitlementReasonCode`.
- `activePlan`: Subscription tier identified by billing.
- `reservationId`: Quota reservation identifier if units were allocated.
- `decisionTimestamp`: Evaluation time.
- `cached`: Flag indicating whether local cached entitlement data was used.
- `degraded`: Flag indicating degraded operation mode.

