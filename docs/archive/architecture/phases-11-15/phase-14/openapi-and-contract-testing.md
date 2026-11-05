# Module 14 — OpenAPI Specification & Contract Testing

## 1. Machine-Readable OpenAPI 3.0.3 Contract

The canonical machine-readable contract specification for the Notification Service is maintained at:
- `services/hyrrapp-notification-service/src/main/resources/openapi/notification-service-openapi-v1.yaml`

### Coverage Summary
- **OpenAPI Version**: `3.0.3`
- **Documented Path Groups**:
  - User Inbox: `/api/v1/notifications`, `/api/v1/notifications/unread`, `/api/v1/notifications/unread-count`, `/api/v1/notifications/{id}`, `/api/v1/notifications/{id}/read`, `/api/v1/notifications/read-all`, `/api/v1/notifications/{id}/dismiss`
  - Preferences: `/api/v1/notification-preferences` (plus documented `/api/notifications/preferences` aliases)
  - Admin Delivery Diagnostics: `/api/v1/admin/notification-deliveries`, `/api/v1/admin/notification-deliveries/stats`, `/api/v1/admin/notification-deliveries/{id}`
  - Internal S2S: `/internal/v1/notifications/create`, `/internal/v1/notifications/dispatch`, `/internal/v1/notifications/webhook`
- **Documented Security Schemes**:
  - `bearerAuth` (HTTP Bearer JWT)
  - `internalServiceKey` (`X-Internal-Service-Key` API Key Header)
- **Documented Schemas**:
  - `NotificationResponse`, `CreateNotificationCommand`, `NotificationPreferenceResponse`, `UpdateNotificationPreferenceRequest`, `UnreadNotificationCountResponse`, `NotificationDeliveryResponse`, `NotificationDispatchRequest`, `WebhookDispatchRequest`, `ErrorApiResponse`, and `ApiResponse*` / `PageResponse*` wrappers.

---

## 2. Automated Contract Verification Strategy

`Module14NotificationApiContractAndCompatibilityTest` verifies the live Spring MVC controllers, Jackson serialization rules, Jakarta Bean Validation constraints, and security filters directly against the contract specification:

1. **Dual-Path Contract Parity (`testDualVersionedAndLegacyEndpointCompatibility`)**:
   - Asserts that `/api/notifications/**` and `/api/v1/notifications/**` return identical JSON envelopes and that internal persistence columns (`userEmail`, `idempotencyKey`) are excluded from `NotificationResponse`.
2. **Tolerant Reader Deserialization (`testForwardCompatibleJsonDeserializationAndPreferenceAliases`)**:
   - Sends unrecognized future JSON fields to `PUT /api/v1/notification-preferences` and verifies `200 OK` acceptance and persistence parity across `/api/notifications/preferences`.
3. **Validation & Error Envelope Contract (`testValidationAndConsistentBadRequestErrorContracts`)**:
   - Verifies that missing required fields, out-of-range `calendarReminderLeadTimeMinutes`, oversized `title` (`> 200` chars), non-numeric path IDs (`/api/v1/notifications/not-a-valid-id`), and unknown enum literals return `400 Bad Request` (`code: "BAD_REQUEST"`) without leaking stack traces or Hibernate internals.
4. **Pagination Clamping (`testPaginationBoundaryClamping`)**:
   - Verifies `page=-5` clamps to `0` and `size=500` clamps to `50`.
5. **Security, Ownership & Cross-Tenant Isolation (`testSecurityOwnershipAndCrossTenantIsolation`)**:
   - Verifies `401 Unauthorized` for unauthenticated calls, `404 Not Found` for cross-user and cross-tenant (`companyId=20` accessing `tenantId=10`) requests, and `403 Forbidden` for non-admin access to admin delivery endpoints.
6. **S2S Header Idempotency & Correlation (`testInternalS2SHeadersAndIdempotencyDeduplication`)**:
   - Verifies `Idempotency-Key` and `X-Correlation-ID` header propagation and retry deduplication on `POST /internal/v1/notifications/create`.
7. **Classpath OpenAPI Completeness (`testOpenApiSpecificationCompleteness`)**:
   - Verifies `openapi/notification-service-openapi-v1.yaml` is bundled on the classpath and contains all canonical path and schema definitions.

