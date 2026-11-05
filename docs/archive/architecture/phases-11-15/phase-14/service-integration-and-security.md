# Module 14 — Service Integration, Idempotency & Security

## 1. Service-to-Service (S2S) Integration Contract

Upstream HirrApp domain services (Identity, Application, Interview, Company, Billing, and the Monolith proxy bridge `NotificationInternalClient`) integrate with the Notification Service through two controlled channels:

1. **Synchronous Internal REST API (`/internal/v1/notifications/**` and `/internal/notifications/**`)**:
   - Protected by `InternalNotificationAuthFilter` requiring `X-Internal-Service-Key` (or `X-Internal-Secret`) and `X-Caller-Service`.
   - Unauthorized requests without a valid internal service key are immediately rejected with `403 Forbidden` (`UNAUTHORIZED_INTERNAL_CALL`).
2. **Asynchronous Durable Event Ingestion (`NotificationDomainEventConsumer` + `NotificationConsumerInboxCoordinator`)**:
   - Domain events published via the transactional outbox (`Module 13`) are deduplicated in `notification_consumer_inbox` (`uk_notification_inbox_event_consumer`) and translated into `CreateNotificationCommand` calls.

---

## 2. Idempotency & Correlation Propagation

### 2.1 Header & Payload Idempotency Resolution
On `POST /internal/v1/notifications/create` (and `/internal/notifications/create`), `InternalNotificationController` resolves the idempotency key in priority order:
1. `command.getIdempotencyKey()` in the JSON body.
2. `Idempotency-Key` HTTP request header.
3. `X-Idempotency-Key` HTTP request header.

When a duplicate request arrives with an already-processed idempotency key, `NotificationServiceImpl.createNotification(...)` looks up the existing `Notification` via `notificationRepository.findByIdempotencyKey(...)` (and handles concurrent race conditions via `DataIntegrityViolationException` fallback) and returns `200 OK` with the existing `NotificationResponse`.

### 2.2 Correlation ID Propagation
- `InternalNotificationController` extracts `X-Correlation-ID` from the HTTP request header when `command.getCorrelationId()` is not explicitly populated in the JSON body.
- `correlationId` is persisted in `notifications.correlation_id` and returned in `NotificationResponse.correlationId`.

---

## 3. Authentication, Ownership & Multi-Tenant Isolation

1. **JWT & Gateway Identity Resolution (`NotificationJwtAuthenticationFilter`)**:
   - Validates Bearer JWT signatures and extracts `userId`, `email`, `role`, and `companyId`.
   - Automatically binds `InternalTenantContext.setTenantId(companyId)` for the duration of the HTTP request and clears it in a `finally` block.
2. **Strict User & Tenant Ownership Enforcement**:
   - `userId` is never accepted as a query parameter on user-facing inbox or preference endpoints; it is always resolved from the authenticated `NotificationPrincipal`.
   - `NotificationServiceImpl` verifies both `notification.userId == callerUserId` and `notification.tenantId == InternalTenantContext.getCompanyId()`. Cross-user or cross-tenant access attempts return HTTP `404 Not Found` (`RESOURCE_NOT_FOUND`), preventing resource enumeration across users or tenants.
3. **Admin RBAC Enforcement**:
   - `/api/v1/admin/notification-deliveries/**` and `/api/admin/notification-deliveries/**` require `ROLE_ADMIN`, `ROLE_SUPERADMIN`, or `ROLE_INTERNAL_SERVICE` at both the `SecurityFilterChain` and `@PreAuthorize` levels.

