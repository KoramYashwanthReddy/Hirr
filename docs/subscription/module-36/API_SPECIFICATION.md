# Module 36: Super Admin Concurrency Diagnostics API Specification

## 1. Endpoints Overview

All endpoints in Module 36 require Super Admin authentication (`hasRole('SUPER_ADMIN')` via `BillingOwnershipGuard.assertSuperAdmin()`).

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/v1/admin/concurrency-diagnostics/metrics` | Retrieves aggregated conflict counters and recent 50 conflict events. |
| `GET` | `/api/v1/admin/concurrency-diagnostics/recent-conflicts` | Returns the circular buffer of recent concurrency events. |
| `POST` | `/api/v1/admin/concurrency-diagnostics/reset` | Resets all conflict counters and clears the event buffer. |

---

## 2. API Contract & Schemas

### 2.1 Get Concurrency Metrics (`GET /api/v1/admin/concurrency-diagnostics/metrics`)
#### Request:
- Headers: `Authorization: Bearer <super_admin_jwt>`

#### Response (200 OK):
```json
{
  "success": true,
  "message": "Concurrency diagnostics metrics retrieved successfully",
  "data": {
    "optimisticConflictsCount": 14,
    "pessimisticLockTimeoutsCount": 2,
    "duplicateRenewalsSuppressedCount": 8,
    "doubleRefundsPreventedCount": 3,
    "seatAllocationConflictsCount": 5,
    "idempotencyReplaysCount": 21,
    "totalConflictsTracked": 53,
    "recentEvents": [
      {
        "eventType": "DOUBLE_REFUND_PREVENTED",
        "resourceType": "PaymentTransaction",
        "resourceId": "201",
        "details": "Proposed total refunds 5500.00 would exceed transaction amount 5000.00 (already refunded: 4000.00)",
        "timestamp": "2026-10-18T13:25:00"
      },
      {
        "eventType": "DUPLICATE_RENEWAL_SUPPRESSED",
        "resourceType": "Subscription",
        "resourceId": "101",
        "details": "Subscription currentPeriodEnd is already past expected date. Renewal suppressed.",
        "timestamp": "2026-10-18T13:20:10"
      }
    ]
  }
}
```

---

## 3. Standard HTTP 409 Conflict Contract

When an unresolvable concurrency collision occurs at the API boundary, `GlobalExceptionHandler` formats the response without leaking database internals:

```json
{
  "success": false,
  "message": "The requested resource was concurrently modified by another transaction. Please reload authoritative state and retry.",
  "data": null,
  "errorCode": "CONCURRENCY_CONFLICT",
  "path": "/api/v1/subscriptions/100"
}
```
