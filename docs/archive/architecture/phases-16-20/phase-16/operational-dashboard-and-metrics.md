# Module 16: Operational Dashboard & Traceable Metrics Specification

## 1. Time-Window Resolution & Validation (`GET /api/v1/admin/notification-control-center/dashboard`)
The Operational Dashboard endpoint supports standard preset windows (`1h`, `24h`, `7d`, `30d`) and custom ISO-8601 `from`/`to` timestamps:
- **Preset Windows**: `1h` (`now - 1h`), `24h` (`now - 24h`), `7d` (`now - 7d`), `30d` (`now - 30d`).
- **Validation Rules**:
  - Unknown `window` values throw `IllegalArgumentException` -> HTTP `400 Bad Request`.
  - Custom ranges missing either `from` or `to`, malformed ISO timestamps, inverted ranges (`from > to`), or ranges exceeding `90 days` throw `IllegalArgumentException` -> HTTP `400 Bad Request`.

## 2. Traceable Database Aggregations
Every metric returned by `SuperAdminNotificationControlCenterService.getDashboardSummary(...)` is computed directly from PostgreSQL/JPA repositories:

### 2.1 Notification Domain Metrics (`notifications` table)
- `totalInWindow`: `NotificationRepository.countByCreatedAtBetween(from, to)`
- `unreadInWindow`: `NotificationRepository.countByStatusAndCreatedAtBetween(UNREAD, from, to)`
- `readInWindow`: `NotificationRepository.countByStatusAndCreatedAtBetween(READ, from, to)`
- `byLifecycleStatus`: Exact count per `NotificationLifecycleStatus` (`ACCEPTED`, `VALIDATED`, `PERSISTED`, `SCHEDULED`, `DISPATCHED`, `DELIVERED`, `READ`, `SUPPRESSED`, `FAILED`, `DEAD_LETTERED`, `EXPIRED`, `CANCELLED`).
- `byChannel`: Exact count per `NotificationChannel` (`IN_APP`, `EMAIL`, `BOTH`).
- `oldestPendingCreatedAt` & `oldestPendingAgeSeconds`: Oldest notification in `ACCEPTED`, `VALIDATED`, or `SCHEDULED` state.

### 2.2 Outbound Delivery Metrics (`notification_delivery_records` table)
- `totalAttemptsInWindow`: `NotificationDeliveryRecordRepository.countByCreatedAtBetween(from, to)`
- `queued`, `sent`, `delivered`, `failed`, `suppressed`: Exact status counts via `countByStatusAndCreatedAtBetween(...)`.
- `deliverySuccessRatePercent`: `((sent + delivered) / totalAttemptsInWindow) * 100`, rounded to 2 decimal places (`0.0` when `totalAttemptsInWindow == 0`).
- `failureRatePercent` & `suppressionRatePercent`: Computed with zero-division protection.
- `oldestQueuedCreatedAt` & `oldestQueuedAgeSeconds`: Oldest delivery record in `QUEUED` state.

### 2.3 Consumer Inbox & Event Processing Metrics (`notification_consumer_inbox` table)
- `totalEventsInWindow`, `receivedInWindow`, `processingInWindow`, `processedInWindow`, `retryPendingInWindow`, `quarantinedInWindow`.
- `activeBacklogCount`: Global count of `PROCESSING + RETRY_PENDING` events.
- `globalQuarantinedCount`: Global count of `QUARANTINED` events requiring operator attention.
- `oldestPendingEventCreatedAt` & `oldestPendingEventAgeSeconds`: Oldest inbox entry in `RECEIVED`, `PROCESSING`, or `RETRY_PENDING`.

## 3. Explicit Metric Availability & Honesty Metadata
The `metricAvailability` map in the response explicitly distinguishes verified database metrics from telemetry outside the Notification Service's scope:
- `"notifications.totalInWindow": "EXACT_DB_QUERY"`
- `"notifications.byLifecycleStatus": "EXACT_DB_QUERY"`
- `"notifications.byChannel": "EXACT_DB_QUERY"`
- `"deliveries.statusBreakdown": "EXACT_DB_QUERY"`
- `"consumerInbox.statusBreakdown": "EXACT_DB_QUERY"`
- `"externalSmtpProviderBounceWebhookLatency": "UNAVAILABLE_IN_CURRENT_ARCHITECTURE"`
- `"producerSideOutboxLagAcrossExternalServices": "UNAVAILABLE_IN_NOTIFICATION_DB_SCOPE"`

