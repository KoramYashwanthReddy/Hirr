# Module 15 — Notification Security Architecture

## 1. Executive Summary

Module 15 establishes a defense-in-depth security, tenant-isolation, purpose-based consent, and cross-service authorization foundation for the HirrApp Notification Service (`services/hyrrapp-notification-service`).

Every notification request—whether originating from an authenticated browser user, an API Gateway proxy route, an internal synchronous microservice call, a domain event consumer, or a scheduled retry job—is evaluated across five distinct security boundaries:
1. **Authentication Boundary**: Cryptographic JWT signature and expiration validation (`NotificationJwtTokenProvider` + `NotificationJwtAuthenticationFilter`) for user/admin calls, and `X-Internal-Service-Key` + `APPROVED_CALLERS` allow-list verification (`InternalNotificationAuthFilter`) for internal service-to-service (S2S) calls.
2. **Trusted Identity Propagation Boundary**: Gateway-forwarded identity headers (`X-User-Id`, `X-User-Email`, `X-User-Role`, `X-Company-Id`) are trusted **only** when accompanied by a verified `X-Internal-Service-Key`. Unverified caller-supplied identity headers are rejected and logged as spoofing attempts.
3. **Resource & Tenant Ownership Boundary**: `NotificationJwtAuthenticationFilter` binds `InternalTenantContext` from the verified JWT `companyId` (or gateway header) and clears it in a `finally` block. Repository queries (`findTenantSafeByIdAndUserId`, `markAllAsReadTenantSafe`) and S2S creation methods enforce strict user and tenant isolation.
4. **Purpose-Based Consent & Policy Boundary**: `NotificationConsentPolicyEvaluator` classifies notifications into five communication purposes (`ESSENTIAL_SECURITY_AND_COMPLIANCE`, `RECRUITMENT_TRANSACTIONAL`, `SCHEDULE_AND_REMINDER`, `VERIFICATION_WORKFLOW`, `OPTIONAL_GENERAL_AND_SOCIAL`), enforces fail-closed suppression for optional messages when the preference store is unavailable, and re-evaluates consent immediately prior to scheduled email retries (preventing TOCTOU post-withdrawal sends).
5. **Privacy & Data Minimization Boundary**: Embedded tokens (`Bearer ...`, `eyJ...`) and secret key-value pairs (`password=...`, `api_key=...`) are automatically redacted prior to persistence and delivery, internal persistence fields are excluded from public DTOs, and email addresses are masked in operational utilities.

---

## 2. Actor & Operation Security Matrix

| Operation | Required Identity | Authorization Boundary | Tenant Boundary | Consent / Policy Check |
|---|---|---|---|---|
| **Read own notifications** (`GET /api/v1/notifications/**`) | Authenticated User (`NotificationPrincipal`) | `notification.userId == principal.id` (`404` on mismatch) | `notification.tenantId == principal.companyId` (or `NULL` global notice) | Read-time inbox access (not a delivery-consent gate) |
| **Mark own notification as read / delete** (`PATCH/DELETE /api/v1/notifications/{id}`) | Authenticated User (`NotificationPrincipal`) | `notification.userId == principal.id` (`404` on mismatch) | `notification.tenantId == principal.companyId` (`markAllAsReadTenantSafe`) | Not applicable |
| **Read / update own preferences** (`GET/PUT /api/v1/notification-preferences`) | Authenticated User (`NotificationPrincipal`) | `preference.userId == principal.id` | User-scoped preference record | Authoritative source of user opt-in/opt-out state |
| **Create notification via S2S API** (`POST /internal/v1/notifications/create`) | Authenticated Service (`X-Internal-Service-Key` + approved `X-Caller-Service`) | `ROLE_INTERNAL_SERVICE` | `command.tenantId` must match active `InternalTenantContext` if bound (`403` on mismatch) | `NotificationConsentPolicyEvaluator.evaluate(userId, type)` |
| **Consume domain event** (`NotificationDomainEventConsumer`) | Approved Producer (`APPROVED_EVENT_PRODUCERS`) | Supported `eventVersion` (`1..2`), stripped payload privilege claims | `envelope.tenantId` must match `payload.tenantId` and active `InternalTenantContext` | `NotificationConsentPolicyEvaluator.evaluate(userId, type)` |
| **Retry failed email delivery** (`NotificationReminderScheduler`) | Internal Scheduled Worker | Bounded retry (`attemptCount < maxRetries`) | Preserves notification's original `userId` and `tenantId` | Fresh TOCTOU re-check via `evaluateForRetry(userId, notification)` (`SUPPRESSED` on withdrawal) |
| **Access delivery diagnostics** (`GET /api/v1/admin/notification-deliveries/**`) | Privileged Operator (`ROLE_ADMIN`, `ROLE_SUPERADMIN`, `ROLE_INTERNAL_SERVICE`) | `@PreAuthorize` + `SecurityFilterChain` (`403` for standard users) | Global administrative audit scope | Exposes delivery metadata (`NotificationDeliveryResponse`) without raw message bodies |

