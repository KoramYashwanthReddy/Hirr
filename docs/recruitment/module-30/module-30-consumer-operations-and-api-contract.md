# Module 30 — Consumer Operations & API Contract

## 1. Overview & Security Requirements

Operational inspection, health monitoring, and quarantine remediation endpoints are exposed via `RecruitmentConsumerOperationsController`.
- Base URLs: `/api/v1/recruiter/consumer-inbox` and `/api/v1/admin/recruitment/consumer-inbox`
- Authorization: Requires `ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN`, `ROLE_ADMIN`, or `ROLE_SUPER_ADMIN`.

---

## 2. Endpoint Specifications

### 2.1 Get Consumer Health & Telemetry
- **Method**: `GET /health` or `GET /metrics`
- **Response**: `200 OK`
```json
{
  "success": true,
  "data": {
    "status": "HEALTHY",
    "totalRecords": 150,
    "processedCount": 140,
    "retryPendingCount": 5,
    "quarantinedCount": 3,
    "deadLetterCount": 2,
    "activeLeaseCount": 0,
    "statusBreakdown": {
      "PROCESSED": 140,
      "RETRY_PENDING": 5,
      "QUARANTINED": 3,
      "DEAD_LETTER": 2,
      "PROCESSING": 0
    },
    "timestamp": "2026-10-29T03:48:05.540Z"
  }
}
```

### 2.2 List Quarantined Events
- **Method**: `GET /quarantined`
- **Parameters**: `tenantId` (optional), `page` (default 0), `size` (default 20)
- **Response**: `200 OK` (Paginated `ConsumerInboxDto` items)

### 2.3 Replay Quarantined Event
- **Method**: `POST /replay/{id}`
- **Response**: `200 OK`
```json
{
  "success": true,
  "data": {
    "inboxId": 99,
    "eventId": "evt-replay-test",
    "consumerName": "hyrrapp-recruitment.application-lifecycle-projection",
    "previousStatus": "QUARANTINED",
    "newStatus": "RETRY_PENDING",
    "message": "Event marked for re-delivery and retry processing",
    "replayedAt": "2026-10-29T03:48:05.550Z"
  }
}
```

### 2.4 Recover Stale Processing Claims
- **Method**: `POST /recover-stale`
- **Parameters**: `leaseMinutes` (default 5)
- **Response**: `200 OK` (`{"recoveredCount": 3}`)

### 2.5 Purge Completed Records
- **Method**: `POST /purge`
- **Parameters**: `retentionDays` (default 30)
- **Response**: `200 OK` (`{"purgedCount": 45}`)
