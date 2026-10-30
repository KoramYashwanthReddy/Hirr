# Module 29: Observability & Operational Recovery

## 1. Outbox Observability & Telemetry Metrics
`ReliableOutboxEventPublisher` captures critical operational counters exposed via Micrometer and Spring Boot Actuator (`/actuator/metrics`):

| Metric Name | Type | Description |
| :--- | :--- | :--- |
| `outbox.events.published.success` | Counter | Cumulative successfully published events |
| `outbox.events.published.failure` | Counter | Cumulative transient publish failures |
| `outbox.events.deadletter` | Counter | Poisoned events routed to dead-letter storage |
| `outbox.claims.reclaimed` | Counter | Expired/abandoned claims reclaimed |
| `outbox.events.replayed` | Counter | Dead-letter events re-queued by operators |

## 2. Operational Alerting Thresholds
1. **High Unprocessed Outbox Lag**:
   - Alert when `SELECT count(*) FROM outbox_events WHERE status = 'PENDING' AND available_at < now() - INTERVAL '5 minutes'` exceeds 500.
   - Indicates slow network dispatch or broker unavailability.
2. **Dead-Letter Surge**:
   - Alert when `deadLetterCount` increases by > 5 events within 15 minutes.
   - Indicates schema incompatibility or poison payloads.

## 3. Disaster Recovery & Claim Reclamation
- Scheduled background task `recoverExpiredClaims()` executes periodically.
- Recovers claims older than `claimUntil` (`now() - 30s`) without human intervention if an app instance crashes.

