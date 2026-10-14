# Module 23 — Integration Health Monitoring

## Architectural Overview

Module 23 provides an enterprise-grade, SRE-oriented Integration Health and Observability layer for HirrApp. Built to span across external provider adapters (Module 17), automation workflows (Module 18), outbound webhook endpoints and deliveries (Modules 19–21), and the transactional event bus outbox (Module 22), Module 23 delivers:

- **Unified Diagnostics Facade:** Single aggregated dashboard (`IntegrationHealthDashboardResponse`) combining telemetry across all integration sub-systems.
- **Continuous Component Health Computation:** Rule-based health classification (`HEALTHY`, `DEGRADED`, `UNHEALTHY`, `DISABLED`, `UNKNOWN`) reflecting actual subsystem state rather than synthetic claims.
- **Active Probing & Verification:** Live on-demand pinging and OAuth validation against external service providers via registered adapters (`IntegrationAdapterRegistry`).
- **Deduplicated Alerting Engine:** `IntegrationAlertingEngine` provides an in-memory alert registry with 15-minute cooldown windows, tenant isolation, automatic recovery detection, and user notification dispatch.
- **Multi-Tenant Isolation:** Enforced tenant security at repository and service boundaries preventing cross-tenant leakage or probe attacks.
- **Enterprise UI Dashboard:** A dedicated frontend dashboard located at `/app/integrations/health/` featuring responsive KPI counters, interactive telemetry window selection, live connection verification, and alert acknowledgment workflows.

## Health State Rules & Classification Matrix

| Component | State: HEALTHY | State: DEGRADED | State: UNHEALTHY | State: DISABLED | State: UNKNOWN |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **External Providers** | Connected, recent probe succeeded, error count = 0 | Intermittent errors, slow response time, retry required | Connection failed, OAuth expired, error status | Instance disabled by user (`enabled = false`) | Never probed / no validation capability |
| **Webhook Endpoints** | Delivery success rate &ge; 95%, 0 dead letters | Delivery success rate 75%–94%, or backlog age &gt; 5m | Delivery success rate &lt; 75%, or dead letters &ge; 1 | Endpoint deactivated (`active = false`) | 0 deliveries in current telemetry window |
| **Automation Workflows** | Execution success rate &ge; 95%, 0 stalled | Execution success rate 75%–94%, or stalled runs &gt; 0 | Execution success rate &lt; 75% over &ge; 3 executions | All rules paused or 0 active rules | No executions recorded in time window |
| **Event Bus Outbox** | Backlog &le; 5, no stalled events | Backlog 6–20, or oldest event age &ge; 5m | Backlog &gt; 20, or oldest event age &ge; 15m | N/A (Core infrastructure) | No events or activity recorded |

> [!IMPORTANT]
> The system strictly adheres to the principle of not inventing success: when no telemetry signals or configuration exist for a tenant, overall health returns `UNKNOWN` rather than falsely declaring `HEALTHY`.

## Alerting Engine & Storm Prevention

The `IntegrationAlertingEngine` protects tenants and operations teams from notification fatigue and alert storms:

1. **Unique Fingerprinting (`alertKey`):** Alerts are keyed by component type and entity ID (e.g., `INSTANCE_UNHEALTHY:14`, `WEBHOOK_DEAD_LETTERS:5`, `EVENTBUS_BACKLOG`).
2. **Cooldown Windows:** Alerts enter a 15-minute cooldown period where repeat notifications are suppressed.
3. **Auto-Resolution:** When a previously failing component returns to healthy operation during telemetry evaluation, the alert state automatically transitions to `RESOLVED`.
4. **User Acknowledgment:** Tenants can acknowledge active alerts with audit notes via `POST /api/v1/integrations/health/alerts/{alertId}/ack`.
5. **Notification Integration:** Directly dispatches in-app notifications using HirrApp's existing `NotificationService` without duplicating delivery pipelines.

## Security & Sensitive Information Scrubbing

- **Credential Masking:** Config metadata containing secrets, OAuth refresh tokens, and webhook HMAC keys are completely excluded from health diagnostic DTOs (`InstanceHealthDetailResponse`, `WebhookHealthDetailResponse`).
- **Error Truncation:** Raw database exceptions or stack traces in `lastErrorSummary` are sanitized and capped at 500 characters to prevent accidental information disclosure.
- **Tenant Authorization:** All queries strictly enforce `principal.getId()` matching `ownerUserId` / `userId`. Non-owned resources yield uniform `404 Not Found` exceptions to prevent identifier enumeration.

## REST API Endpoints

All endpoints are mapped under `/api/v1/integrations/health` and secured via Spring Security:

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/summary?windowMinutes={min}` | Aggregated health summary, KPIs, and active alerts across all components |
| `GET` | `/instances/{id}?windowMinutes={min}` | Detailed health telemetry and status for an external provider instance |
| `POST` | `/instances/{id}/check` | Triggers a live verification probe against the external provider |
| `GET` | `/webhooks/{id}?windowMinutes={min}` | Detailed delivery metrics, backlog count, and dead letter health for an endpoint |
| `GET` | `/workflows?windowMinutes={min}` | Workflow automation rule health, execution pass rate, and stalled count |
| `GET` | `/eventbus?windowMinutes={min}` | Outbox event backlog depth, processing state, and oldest unprocessed age |
| `GET` | `/alerts` | Current active and acknowledged health alerts for authenticated tenant |
| `POST` | `/alerts/{alertId}/ack` | Acknowledges an active health alert |

## Automated Verification

All capabilities are verified through automated unit and integration tests:
- `IntegrationHealthServiceTest`: 10 comprehensive tests covering healthy states, degraded webhook rates, dead-letter unhealthy escalation, disabled systems, unknown telemetry handling, tenant isolation, sensitive secret masking, alert deduplication/cooldown, and live probe execution.
- `IntegrationHealthControllerTest`: 7 tests validating API contract wrapping, parameter binding, and HTTP status codes.
