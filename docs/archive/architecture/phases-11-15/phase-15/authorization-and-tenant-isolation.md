# Module 15 — Authorization & Tenant Isolation

## 1. Roles, Principals & Trust Boundaries

### 1.1 Human User & Admin Principals (`NotificationPrincipal`)
- Extracted by `NotificationJwtAuthenticationFilter` from a cryptographically verified HMAC-SHA JWT (`NotificationJwtTokenProvider`) or from gateway-propagated headers when accompanied by a verified `X-Internal-Service-Key`.
- Contains:
  - `id` (`Long` userId)
  - `email` (`String`)
  - `role` (`String`, normalized to `ROLE_<UPPERCASE>`)
  - `companyId` (`Long` tenant scope)
- **Spoofed Header Protection**: Lookups of `X-User-Id` without an authenticated `NotificationPrincipal` were removed from `NotificationController` and `NotificationPreferenceController`. Furthermore, `NotificationJwtAuthenticationFilter` rejects any `X-User-Id` / `X-User-Role` / `X-Company-Id` headers that do not carry a valid `X-Internal-Service-Key`.

### 1.2 Service Principals (`InternalNotificationAuthFilter`)
- Internal routes (`/internal/notifications/**` and `/internal/v1/notifications/**`) require:
  1. Valid `X-Internal-Service-Key` (or `X-Internal-Secret`) matching `hyrrapp.services.internal-service-key`.
  2. When `X-Caller-Service` is supplied, it must belong to `APPROVED_CALLERS` (`hyrrapp-gateway`, `hyrrapp-identity-service`, `hyrrapp-application-service`, `hyrrapp-interview-service`, `hyrrapp-company-service`, `hyrrapp-jobs-service`, `hyrrapp-profile-service`, `hyrrapp-billing-service`, `monolith`, etc.). Unapproved callers are rejected with HTTP `403 Forbidden` (`UNAUTHORIZED_CALLER_SERVICE`).

---

## 2. Multi-Tenant Resolution & Data-Access Isolation

1. **Request-Lifecycle Tenant Binding**:
   - `NotificationJwtAuthenticationFilter` binds `InternalTenantContext.setTenantId(companyId)` when a valid JWT or verified gateway header provides `companyId`, and guarantees cleanup via `InternalTenantContext.clear()` in a `finally` block.
2. **Repository-Level Tenant Filtering (`NotificationRepository`)**:
   - `findTenantSafeByUserId(userId, tenantId, pageable)`
   - `findTenantSafeByUserIdAndStatus(userId, status, tenantId, pageable)`
   - `countTenantSafeByUserIdAndStatus(userId, status, tenantId)`
   - `findTenantSafeByIdAndUserId(id, userId, tenantId)`
   - `markAllAsReadTenantSafe(userId, tenantId, readAt)`
   - Each query restricts visibility and mutation to notifications where `n.userId = :userId` AND (`:tenantId IS NULL OR n.tenantId IS NULL OR n.tenantId = :tenantId`).
3. **Cross-Tenant S2S Creation & Dispatch Prevention**:
   - In `NotificationServiceImpl.createNotification`, `NotificationDeliveryService.dispatchNotification`, and `NotificationDeliveryService.dispatchWebhook`, if an active `InternalTenantContext` is bound (`boundTenantId != null`) and the request payload specifies a conflicting `tenantId` (`!boundTenantId.equals(request.getTenantId())`), an `AccessDeniedException` (`403 Forbidden`) is thrown immediately.

