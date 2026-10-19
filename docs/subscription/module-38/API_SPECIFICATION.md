# Operational API Specification — Super Admin Outbox Management

Base Paths: `/api/v1/admin/outbox`, `/api/super-admin/outbox`  
Authorization: Requires `ROLE_SUPER_ADMIN`

---

## 1. Outbox Operational Metrics
`GET /api/v1/admin/outbox/metrics`

### Response 200 OK
```json
{
  "success": true,
  "message": "Outbox operational metrics retrieved",
  "data": {
    "pendingCount": 12,
    "processingCount": 2,
    "processedCount": 1540,
    "failedCount": 0,
    "deadLetterCount": 1,
    "oldestPendingAgeSeconds": 14,
    "publishedSuccessCount": 1540,
    "publishedFailureCount": 3,
    "deadLetterCounter": 1,
    "reclaimedClaimsCount": 0
  }
}
```

---

## 2. Paginated Outbox Events Search
`GET /api/v1/admin/outbox/events`

### Query Parameters
- `status` (optional): `PENDING`, `PROCESSING`, `PROCESSED`, `FAILED`, `DEAD_LETTER`
- `eventType` (optional): e.g. `SUBSCRIPTION_ACTIVATED`, `PAYMENT_CONFIRMED`
- `tenantId` (optional): Tenant identifier
- `page` (optional, default: 0)
- `size` (optional, default: 20)

### Response 200 OK
```json
{
  "success": true,
  "message": "Outbox events retrieved",
  "data": {
    "content": [
      {
        "id": 104,
        "eventId": "evt-sub-999",
        "eventType": "SUBSCRIPTION_ACTIVATED",
        "aggregateType": "Subscription",
        "aggregateId": 45,
        "tenantId": "tenant_123",
        "status": "PROCESSED",
        "attemptCount": 1,
        "occurredAt": "2026-10-18T10:00:00",
        "processedAt": "2026-10-18T10:00:02"
      }
    ],
    "totalElements": 1,
    "totalPages": 1
  }
}
```

---

## 3. Outbox Event Details
`GET /api/v1/admin/outbox/events/{eventId}`

---

## 4. Manual Retry for Failed / Dead-Letter Event
`POST /api/v1/admin/outbox/events/{eventId}/retry`

Resets the event status to `PENDING`, sets `available_at = now`, clears claim leases, and records administrative actor notes.

---

## 5. Administrative Event Replay
`POST /api/v1/admin/outbox/events/{eventId}/replay`

Preserves the original stable `eventId`, ensuring consumer idempotency holds while re-dispatching to downstream listeners.

---

## 6. Trigger Immediate Sweep
`POST /api/v1/admin/outbox/publish-pending`

Forces an immediate sweep of pending outbox events across the publisher.
