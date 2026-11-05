# Module 16: Global Notification Registry & Service Dependency Inventory

## 1. Global Notification Registry (`GET /api/v1/admin/notification-control-center/registry`)
The Global Notification Registry combines authoritative code-level `NotificationType` definitions (`55` registered types) with live 24-hour database volume telemetry from `NotificationRepository.countByTypeAndCreatedAtBetween(...)`.

### 1.1 Registry Schema & Attributes
Each registry item returns:
- `type`: Canonical identifier (e.g., `APPLICATION_CREATED`, `INTERVIEW_CREATED`, `COMPANY_SUSPENDED`, `VERIFICATION_SLA_BREACHED`).
- `displayName`: Human-readable title.
- `description`: Domain workflow explanation.
- `producingService`: Authoritative domain producer (`hyrrapp-application-service`, `hyrrapp-interview-service`, `hyrrapp-company-service`, `hyrrapp-calendar-service`, `hyrrapp-auth-service`, `hyrrapp-network-service`, `hyrrapp-notification-service`).
- `communicationPurpose`: Evaluated by `NotificationConsentPolicyEvaluator.classifyPurpose(type)`:
  - `ESSENTIAL_SECURITY_AND_COMPLIANCE` (`4` types — `MANDATORY_NON_OVERRIDABLE`)
  - `RECRUITMENT_TRANSACTIONAL` (`7` types — `USER_OPT_OUT_RESPECTED`)
  - `SCHEDULE_AND_REMINDER` (`12` types — `USER_OPT_OUT_RESPECTED`)
  - `VERIFICATION_WORKFLOW` (`24` types — `USER_OPT_OUT_RESPECTED`)
  - `OPTIONAL_GENERAL_AND_SOCIAL` (`8` types — `USER_OPT_OUT_RESPECTED`)
- `supportedChannels`: `["IN_APP", "EMAIL", "WEBSOCKET_REALTIME"]`
- `plannedChannels`: `["SMS", "PUSH"]`
- `lifecycleStates`: All 12 `NotificationLifecycleStatus` values (`ACCEPTED` through `CANCELLED`).
- `contractVersion`: `"v1"`
- `operationalStatus`: `"OPERATIONAL"`
- `observedVolume24h`: Exact count of notifications persisted for that `NotificationType` in the trailing 24 hours.

### 1.2 Filtering, Sorting & Bounded Pagination
- **Filters**: `search` (substring match across type, display name, description, producer), `producer`, `purpose`, `channel`, `status`.
- **Sorting**: `sortBy` (`type`, `purpose`, `producer`, `volume`) and `sortDir` (`asc`, `desc`).
- **Bounded Pagination**: `page` (`>= 0`) and `size` (clamped between `1` and `50`).

---

## 2. Notification Service & Dependency Inventory (`GET /api/v1/admin/notification-control-center/inventory`)
The inventory endpoint probes live runtime components and reports truthful operational states without fabricating unimplemented channels:

| Component ID | Name | Category | Verified Status | Honesty Semantics |
| :--- | :--- | :--- | :--- | :--- |
| `hyrrapp-notification-service` | Notification Domain Runtime Service | `CORE_SERVICE` | `OPERATIONAL` | Reflects live JVM & DB readiness |
| `notification-postgresql-store` | Notification Dedicated Store (`notification_db`) | `DATABASE` | `OPERATIONAL` / `UNAVAILABLE` | Verified via `Connection.isValid(2)` probe |
| `notification-consumer-inbox` | Transactional Consumer Inbox Coordinator | `EVENT_INGESTION` | `OPERATIONAL` / `DEGRADED_WITH_QUARANTINE` | Reports live `retryPendingCount` & `quarantinedCount` |
| `notification-email-adapter` | Outbound Email Channel Adapter | `DELIVERY_CHANNEL` | `OPERATIONAL` or `SIMULATED` | Reports `SIMULATED` when `hyrrapp.email.enabled=false` |
| `notification-websocket-broker` | In-App Real-Time WebSocket / STOMP Broker | `DELIVERY_CHANNEL` | `OPERATIONAL` | Active `/ws` STOMP broker |
| `notification-retry-scheduler` | Delivery Retry & Consent Re-Evaluation Worker | `BACKGROUND_WORKER` | `OPERATIONAL` | Module 15 TOCTOU-safe retry scheduler |
| `notification-retention-worker` | Data Retention, Expiry & GDPR Worker | `DATA_GOVERNANCE` | `OPERATIONAL` / `DISABLED` | Reflects `NotificationRetentionProperties` |
| `notification-sms-push-channels` | Mobile Push & SMS Delivery Adapters | `DELIVERY_CHANNEL` | `PLANNED` | Explicitly marked `NOT_DEPLOYED` / `NOT_CONFIGURED` |

