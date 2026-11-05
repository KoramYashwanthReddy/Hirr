# HIRRAPP — MODULE 01: BILLING SECURITY FOUNDATION & THREAT REMEDIATION

## 1. Executive Summary

Module 01 establishes a zero-trust, defense-in-depth security foundation across the HirrApp subscription and billing architecture. The remediation resolves critical vulnerabilities identified during the audit, including unauthenticated billing endpoint access, insecure cross-tenant isolation (IDOR), unauthenticated webhook ingress, and frontend hardcoded tenant fallbacks.

The implementation preserves all approved business logic, subscription plans (`FREE`, `PREMIUM`, `PRO`), commercial pricing invariants (`FREE` = ₹1, `PREMIUM` = ₹5, `PRO` = ₹15), and recruitment-specific entitlements.

---

## 2. Threat Remediation Matrix

| Vulnerability ID | Description | Severity | Remediated In | Verification |
|---|---|---|---|---|
| **DEF-01** | Open Billing Endpoints (`permitAll()` on `/api/v1/billing/**` microservice routes) | **CRITICAL** | `BillingSecurityConfiguration.java`, `BillingJwtAuthenticationFilter.java` | `BillingSecurityTest.testUnauthenticatedAccessRejected` (401 Unauthorized) |
| **DEF-02** | Missing Cryptographic JWT Parsing & Principal Extraction in Billing Service | **HIGH** | `BillingJwtTokenProvider.java`, `BillingPrincipal.java` | `BillingSecurityTest.testValidJwtTokenParsing`, `testExpiredTokenRejected` |
| **DEF-03** | Insecure Direct Object Reference (IDOR) & Cross-Tenant Access via `companyId` Parameter | **CRITICAL** | `BillingController.java` (`resolveAndVerifyCompanyId`) | `BillingSecurityTest.testCrossTenantIdorAttemptRejected` (403 Forbidden) |
| **DEF-04** | Insecure / Unsigned Webhook Processing | **HIGH** | `BillingController.java` (HMAC SHA-256 + 5m Replay Window) | `BillingSecurityTest.testWebhookInvalidSignatureRejected`, `testValidWebhookSignatureAccepted` |
| **DEF-05** | Gateway Route Configuration Mismatch Dropping Valid Inbound Webhooks | **HIGH** | `GatewayRouteRegistry.java` (`authRequired = false` on webhook paths) | Gateway Route Unit & Integration Verification |
| **DEF-06** | Hardcoded Tenant ID (`companyId \|\| 1`) in Frontend UI Script | **MEDIUM** | `subscription-billing.js` | Frontend Auth Guard & 401/403 Handling |
| **DEF-07** | Information Disclosure in Error Responses | **LOW** | `BillingExceptionHandler.java` | Standardized `ApiResponse.error()` JSON payload |

---

## 3. Architecture & Security Components

### 3.1 `BillingJwtAuthenticationFilter` & `BillingJwtTokenProvider`
- **Location**: `services/hyrrapp-billing-service/src/main/java/com/hyrrapp/billing/security/`
- Validates HMAC SHA-256 signed Bearer tokens from incoming HTTP `Authorization` headers.
- Extracts `userId`, `email`, `role`, and `companyId` claims into a type-safe `BillingPrincipal`.
- Binds `companyId` to `InternalTenantContext.setTenantId(companyId)` for the thread duration and guarantees cleanup in a `finally` block.
- Supports trusted internal service delegation from `hyrrapp-gateway` via `X-Internal-Service-Key` pre-shared cryptographic handshake.

### 3.2 Endpoint Access Control Matrix

| Endpoint Route | HTTP Method | Authentication | Required Authority / Ownership |
|---|---|---|---|
| `/api/v1/billing/plans` | `GET` | Public | None |
| `/api/v1/billing/webhook/**` | `POST` | Signature | Valid `X-Razorpay-Signature` + Timestamp within 5 mins |
| `/api/v1/billing/subscription` | `GET` | Required | `ROLE_COMPANY_OWNER` or Admin (Tenant matching `companyId`) |
| `/api/v1/billing/checkout` | `POST` | Required | `ROLE_COMPANY_OWNER` (Tenant matching `companyId`) |
| `/api/v1/billing/subscription/cancel` | `POST` | Required | `ROLE_COMPANY_OWNER` (Tenant matching `companyId`) |
| `/api/v1/billing/subscription/cancel-reverse` | `POST` | Required | `ROLE_COMPANY_OWNER` (Tenant matching `companyId`) |
| `/api/v1/billing/subscription/change-plan` | `POST` | Required | `ROLE_COMPANY_OWNER` (Tenant matching `companyId`) |
| `/api/v1/billing/subscriptions/lifecycle/**` | `GET`/`POST` | Required | `ROLE_COMPANY_OWNER` or Admin (Tenant matching `companyId`) |
| `/internal/billing/**` | `GET`/`POST` | Required | Valid Internal HMAC signature (`X-Internal-Signature`) |

### 3.3 Fail-Closed Multi-Tenant Resolution
```java
private Long resolveAndVerifyCompanyId(Long requestedCompanyId, BillingPrincipal principal) {
    Long effectiveCompany = (principal != null && principal.getCompanyId() != null)
            ? principal.getCompanyId()
            : InternalTenantContext.getTenantId();

    if (effectiveCompany == null && (principal == null || !principal.isPlatformAdmin())) {
        throw new BillingAccessDeniedException("Access denied: missing authenticated tenant context");
    }

    if (principal != null && principal.isPlatformAdmin()) {
        return requestedCompanyId != null ? requestedCompanyId : effectiveCompany;
    }

    if (requestedCompanyId == null) {
        return effectiveCompany;
    }

    if (effectiveCompany != null && !effectiveCompany.equals(requestedCompanyId)) {
        throw new BillingAccessDeniedException("Access denied: Cross-tenant company access prohibited");
    }

    return effectiveCompany;
}
```

---

## 4. Verification & Test Execution Summary

### 4.1 Microservice Suite (`services/hyrrapp-billing-service`)
- Command: `mvn test -f services/hyrrapp-billing-service/pom.xml`
- **Result**: `BUILD SUCCESS` (33 tests run, 0 failures, 0 errors)
  - `BillingSecurityTest` (15 tests):
    - `testValidJwtTokenParsing` -> PASS
    - `testExpiredTokenRejected` -> PASS
    - `testUnauthenticatedAccessRejected` -> PASS
    - `testPublicPlansEndpointRemainsAccessible` -> PASS
    - `testPublicWebhookWithoutSignatureRejected` -> PASS
    - `testWebhookInvalidSignatureRejected` -> PASS
    - `testWebhookExpiredTimestampRejected` -> PASS
    - `testValidWebhookSignatureAccepted` -> PASS
    - `testMissingTenantContextFailsClosed` -> PASS
    - `testCrossTenantIdorAttemptRejected` -> PASS
    - `testPlatformAdminCanAccessAnyCompany` -> PASS
    - `testCompanyOwnerCannotAccessWithoutCompanyIdClaim` -> PASS
    - `testTamperedTokenSignatureRejected` -> PASS
    - `testInternalEntitlementsEndpointRejectsUnsignedRequest` -> PASS
    - `testInternalEntitlementsWithValidHmacAccepted` -> PASS
  - `BillingServiceIntegrationTest` (8 tests):
    - Commercial pricing invariants, idempotency, webhook processing, HMAC caller verification -> PASS
  - `Module26SubscriptionLifecycleAndBillingTest` (10 tests):
    - Plan state machine, cancellation scheduling, reversal, immediate termination, expiration sweep, optimistic locking, tenant isolation -> PASS

### 4.2 Core Monolith Architecture Suite (`com.hyrrapp`)
- Command: `mvn test -Dtest=SubscriptionModule01ArchitectureTest`
- **Result**: `BUILD SUCCESS` (5 tests run, 0 failures, 0 errors)

