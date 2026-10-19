# Module 26 — Integration Alerts & Notifications

## Overview
Module 26 delivers an enterprise-grade **Integration Alerts and Notifications** system for HirrApp. It monitors authoritative operational telemetry across HirrApp's existing integration infrastructure (Modules 17–25), detects threshold-crossing failures, prevents alert storms via cooldown windows and fingerprint deduplication, enforces strict incident lifecycle states (Active, Acknowledged, Resolved, Suppressed), and dispatches durable notifications across in-app and email channels.

---

## 1. Architecture & Design Principles

```
[Operational Infrastructure (M17–M25)]
   ├── Integration Instances (Health: UNHEALTHY / DEGRADED)
   ├── Webhook Deliveries (Delivery failure rate spikes)
   ├── Webhook Dead-Letter Queue (Accumulated dead letters)
   ├── Automation Executions (Workflow failure rates)
   ├── Transactional Outbox (Pending / failed backlog)
   └── OAuth Credentials (Validation failures / expiration)
             │
             ▼
[IntegrationAlertEvaluationService]
   ├── Evaluates enabled alert rules (bounded windows)
   ├── Computes deterministic incident fingerprint: `RULE-{id}:{componentType}:{componentId}`
   ├── Incident Deduplication:
   │     ├── If existing ACTIVE / ACKNOWLEDGED incident:
   │     │      increments occurrenceCount, updates lastDetectedAt & currentValue
   │     └── If new condition:
   │            creates IntegrationAlertIncident with status ACTIVE
   ├── Auto-Resolution Engine:
   │     └── Automatically transitions resolved incidents to RESOLVED when condition clears
             │
             ▼
[IntegrationAlertNotificationDispatcher]
   ├── Cooldown Window (default 15 min): suppresses recurring notifications
   ├── In-App Notification Channel (`NotificationService.createNotification`)
   ├── Email Channel (`EmailCommunicationService.sendEmail`)
   └── Audit Logging (`IntegrationAlertNotificationLog`)
             │
             ▼
[REST APIs & Frontend Alerts Dashboard]
   ├── `/api/v1/integrations/alerts/**`
   └── `/app/integrations/alerts/` (Summary metrics, live search, triage drawer, rule builder)
```

---

## 2. Supported Alert Conditions

1. **`INTEGRATION_HEALTH_DEGRADED`**:
   - Triggers when an integration instance (`IntegrationInstance`) transitions to `DEGRADED` or `UNHEALTHY`.
   - Authoritative source: `IntegrationInstanceRepository` (health checks from Module 23).
2. **`WEBHOOK_DELIVERY_FAILURE_RATE`**:
   - Triggers when webhook deliveries in the evaluation window exceed the failure percentage threshold (e.g., &ge; 20%).
   - Authoritative source: `WebhookDeliveryRepository` (status `FAILED` or `DEAD_LETTERED`).
3. **`WEBHOOK_DEAD_LETTER_THRESHOLD`**:
   - Triggers when unrecovered dead-letter queue count exceeds the threshold (e.g., &ge; 1).
   - Authoritative source: `WebhookDeadLetterRepository`.
4. **`WORKFLOW_FAILURE_RATE`**:
   - Triggers when workflow automation executions in the evaluation window exceed the failure percentage threshold (e.g., &ge; 25%).
   - Authoritative source: `AutomationExecutionRepository` (status `FAILED`).
5. **`EVENT_BUS_BACKLOG`**:
   - Triggers when transactional outbox backlog (pending + failed events) exceeds the threshold (e.g., &ge; 10).
   - Authoritative source: `OutboxEventRepository`.
6. **`INTEGRATION_FAILURE_SPIKE`**:
   - Triggers on overall failure volume across integration delivery endpoints.
7. **`OAUTH_TOKEN_EXPIRING`**:
   - Triggers when credentials fail validation or expire.

---

## 3. Incident Lifecycle & Deduplication

### Lifecycle States
- **`ACTIVE`**: Incident condition currently detected and requiring triage.
- **`ACKNOWLEDGED`**: Incident acknowledged by an authorized user (`acknowledgedBy` and `acknowledgedAt` tracked). Alert remains open until underlying failure is fixed.
- **`RESOLVED`**: Incident marked resolved manually by an operator (with resolution notes) or automatically by the evaluator once operational signals return below threshold (`resolvedBy = SYSTEM_AUTO_RESOLVER`).
- **`SUPPRESSED`**: Suppressed during cooldown window to prevent notification loops and alert storms.

### Deduplication Guarantee
- Fingerprint format: `RULE-{ruleId}:{componentType}:{componentId}`.
- Repeated observations update the existing incident in-place, incrementing `occurrenceCount` and `lastDetectedAt`, instead of polluting the database with duplicate records.

---

## 4. Notification Channels & Cooldown Protection

- **Channels Supported**: `IN_APP`, `EMAIL`, and `BOTH`.
- **Cooldown Window**: Configurable per rule (default 15 minutes). Repeated observations during cooldown record `SUPPRESSED_COOLDOWN` in `IntegrationAlertNotificationLog` without re-notifying users.
- **Fail-Safe Dispatch**: Dispatcher catches any transient notification errors, logs them safely in `IntegrationAlertNotificationLog` with status `FAILED`, and never disrupts core evaluation or integration execution.
- **No Holding DB Locks**: Notification dispatch runs safely without holding transactional locks.

---

## 5. Security & Isolation

- **Authentication**: All `/api/v1/integrations/alerts/**` endpoints require an authenticated `UserPrincipal`.
- **Owner & Tenant Isolation**: Standard users can only view, create, acknowledge, or resolve incidents and rules belonging to their account (`userId = principal.getId()`). Foreign records return `ResourceNotFoundException` to prevent ID enumeration.
- **Role-Based SuperAdmin Access**: SuperAdmins can view system-wide incidents and manage platform-level rules.
- **Redaction**: No secret keys, OAuth tokens, or stack traces are ever persisted in alert summaries or delivery logs.

---

## 6. REST API Endpoints

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/v1/integrations/alerts/metrics` | Summary KPI metrics (active, critical, error, warning, acked, resolved 24h) |
| `GET` | `/api/v1/integrations/alerts` | Search incidents with filters (`status`, `severity`, `componentType`, `from`, `to`, `page`, `size`) |
| `GET` | `/api/v1/integrations/alerts/{id}` | Incident detail with rule, notification history, and Activity Explorer trace URL |
| `POST` | `/api/v1/integrations/alerts/{id}/acknowledge` | Acknowledge incident with optional triage notes |
| `POST` | `/api/v1/integrations/alerts/{id}/resolve` | Resolve incident with resolution summary |
| `GET` | `/api/v1/integrations/alerts/rules` | List accessible alert rules |
| `POST` | `/api/v1/integrations/alerts/rules` | Create custom alert rule |
| `PUT` | `/api/v1/integrations/alerts/rules/{ruleId}` | Update alert rule parameters |
| `PATCH` | `/api/v1/integrations/alerts/rules/{ruleId}/toggle` | Enable or disable alert rule |
| `DELETE` | `/api/v1/integrations/alerts/rules/{ruleId}` | Delete alert rule |
| `POST` | `/api/v1/integrations/alerts/evaluate` | Trigger on-demand alert evaluation cycle |
| `GET` | `/api/v1/integrations/alerts/notifications` | Delivery logs with status and error diagnostics |

---

## 7. Frontend Dashboard

- **Location**: `/app/integrations/alerts/` (`index.html`, `style.css`, `api.js`, `script.js`).
- **Features**:
  - Live metric KPI cards with severity indicators.
  - Tabs: Active Alerts, Alert History, Alert Rules, Delivery Logs.
  - Multi-criteria filter toolbar (text search, severity, status, component type, auto-refresh).
  - Incident Detail slide-out drawer with direct correlation link to Activity Explorer (Module 25).
  - Interactive modals for Acknowledge, Resolve, and Rule Creation.
  - Navigation integrated into Integrations Hub navbar (`/app/integrations/index.html`).
