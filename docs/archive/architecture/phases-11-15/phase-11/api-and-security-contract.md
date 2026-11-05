# Module 11 — API & Security Contract Specification

## 1. Scope & Categorization

The Notification Service exposes two distinct API surfaces:
1. **Internal Service-to-Service (S2S) APIs** (`/internal/notifications/**`, `/internal/v1/notifications/**`): Protected by pre-shared keys, HMAC signatures, caller allowlists, and the S2S authorization matrix.
2. **User-Facing & Tenant Ingress APIs** (`/api/notifications/**`, `/api/v1/notifications/**`): Protected by JWT Bearer tokens and tenant/user scoping.

---

## 2. API Endpoint Inventory

| Endpoint | HTTP Method | Access Level | Description |
| :--- | :---: | :---: | :--- |
| `/internal/notifications/create` | `POST` | Internal S2S | Creates a canonical notification domain record under internal service authority. |
| `/internal/notifications/dispatch` | `POST` | Internal S2S | Dispatches a direct notification event across configured delivery channels. |
| `/internal/notifications/webhook` | `POST` | Internal S2S | Queues and dispatches an outbound webhook payload to an enterprise partner URL. |
| `/api/notifications` | `GET` | User / Authenticated | Retrieves paginated user notifications, ordered by creation date descending. |
| `/api/notifications/unread` | `GET` | User / Authenticated | Retrieves unread user notifications. |
| `/api/notifications/unread-count` | `GET` | User / Authenticated | Returns aggregate count of unread notifications for badge rendering. |
| `/api/notifications/{id}` | `GET` | User / Authenticated | Retrieves specific notification by ID (scoped to authenticated user). |
| `/api/notifications/{id}/read` | `PATCH` / `POST` | User / Authenticated | Marks a specific notification as `READ` and broadcasts unread counter update. |
| `/api/notifications/read-all` | `POST` / `PATCH` | User / Authenticated | Marks all unread notifications for the user as `READ`. |
| `/api/notifications/{id}` | `DELETE` | User / Authenticated | Deletes a notification from the user's inbox. |
| `/api/notifications/preferences` | `GET` | User / Authenticated | Retrieves the user's category and channel notification preferences. |
| `/api/notifications/preferences` | `PUT` | User / Authenticated | Updates category suppression and channel gating preferences. |
| `/api/admin/notification-deliveries` | `GET` | Admin (`ROLE_ADMIN`) | Audits delivery attempt records, status, and failure diagnostics. |
| `/api/admin/notification-deliveries/stats`| `GET` | Admin (`ROLE_ADMIN`) | Returns delivery statistics across channels. |

---

## 3. Internal S2S Security Contract

### 3.1 Request Headers Required for Internal Endpoints
- `X-Internal-Service-Key`: Pre-shared secret key matching `hyrrapp.services.internal-service-key`.
- `X-Caller-Service`: Verified caller workload identity (e.g. `hyrrapp-gateway`, `hyrrapp-interview`, `hyrrapp-billing-service`).
- `X-Tenant-Id`: Optional company/tenant tenancy identifier propagated to context.
- `X-Correlation-ID`: Distributed correlation trace identifier.

### 3.2 Internal Create Command Request Schema (`CreateNotificationCommand`)
```json
{
  "tenantId": 4001,
  "userId": 2007,
  "userEmail": "candidate@example.com",
  "type": "COMPANY_APPROVED",
  "channel": "IN_APP",
  "title": "Company Verified",
  "message": "Your enterprise company workspace has been activated.",
  "relatedResourceType": "COMPANY",
  "relatedResourceId": 4001,
  "idempotencyKey": "idemp-s2s-1101",
  "sourceEventId": "evt-comp-4001",
  "correlationId": "c-trace-m11-99"
}
```

### 3.3 Response Schema (`NotificationResponse`)
```json
{
  "success": true,
  "message": "Notification created successfully",
  "data": {
    "id": 1,
    "tenantId": 4001,
    "userId": 2007,
    "type": "COMPANY_APPROVED",
    "channel": "IN_APP",
    "lifecycleStatus": "COMPLETED",
    "title": "Company Verified",
    "message": "Your enterprise company workspace has been activated.",
    "status": "UNREAD",
    "relatedResourceType": "COMPANY",
    "relatedResourceId": 4001,
    "correlationId": "c-trace-m11-99",
    "sourceEventId": "evt-comp-4001",
    "createdAt": "2026-10-30T22:39:20"
  }
}
```

---

## 4. Tenant Isolation & IDOR Protection

1. **Insecure Direct Object Reference (IDOR) Defense**:
   All user-facing operations query exclusively by composite keys `(id, userId)`:
   ```java
   Notification notification = notificationRepository.findByIdAndUserId(id, userId)
       .orElseThrow(() -> new ResourceNotFoundException("Notification", "id", id));
   ```
   If User B attempts to access `/api/notifications/1` belonging to User A, the service returns `404 Not Found`, giving zero indication that the resource exists.
2. **Tenant Scoping**:
   For enterprise notifications carrying a `tenantId`, filtering verifies that callers belonging to Company A cannot view or manipulate notifications assigned to Company B.
3. **Internal Key Shielding**:
   External client requests entering via `hyrrapp-gateway` have any forged `X-Internal-Service-Key` or `X-Caller-Service` headers stripped by `GatewayHeaderSanitizationFilter` before forwarding.

