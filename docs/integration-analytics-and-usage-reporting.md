# Module 24 — Integration Analytics and Usage Reporting

## Architectural Overview

Module 24 implements a production-oriented Integration Analytics and Usage Reporting system for HirrApp. Spanning across external provider adapters (Module 17), automation workflows (Module 18), webhook endpoint deliveries (Modules 19–21), and the transactional event bus outbox (Module 22), Module 24 provides:

- **Unified Analytics Facade:** An aggregated analytics overview (`AnalyticsOverviewResponse`) summarizing total operations, overall success rate, latency trends, and period-over-period performance comparisons across all four integration subsystems.
- **Bounded Reporting Windows & Time Grouping:** Support for hourly, daily, weekly, and monthly time-bucketed aggregation intervals over bounded reporting windows (24 hours, 7 days, 30 days, up to a strict maximum of 90 days to prevent unbounded query execution).
- **Accurate Metric Calculations:**
  - Strict distinction between **unique business events/deliveries** and **delivery/execution attempts** (retries and replays are tracked as attempt overhead, not double-counted as distinct business events).
  - Explicit distinction between workflow executions and individual workflow rule actions.
  - Calculation of real latency percentiles (average, min, max, median/p50, p90, p95) based on authoritative timestamp pairs (`createdAt`, `startedAt`, `completedAt`, `occurredAt`, `processedAt`).
- **AI & External Provider Usage Transparency:** Clear reporting of active provider instances and activity logs, with transparent documentation that the stateless OpenAI screening adapter does not persist token counts or calculate provider billing; preventing any fabrication or estimation of synthetic token metrics.
- **RFC 4180 CSV Export:** Audited, bounded export endpoint (`GET /api/v1/integrations/analytics/export`) streaming sanitised, formatted CSV records for offline analysis and auditing.
- **Multi-Tenant Ownership Isolation:** Server-side enforcement ensuring all queries are bounded strictly by the authenticated `UserPrincipal.getId()`. Any attempt to query resources owned by other tenants returns uniform `404 Not Found` exceptions.
- **Enterprise Web UI:** Dedicated dashboard at `/app/integrations/analytics/` with responsive KPI cards, period comparison delta indicators (+/- %), interactive timeline chart, subsystem breakdown, latency percentiles, and CSV export.

---

## Metrics Dictionary & Semantic Definitions

| Metric | Definition | Data Source | Time Basis | Edge Cases & Limitations |
| :--- | :--- | :--- | :--- | :--- |
| **Total Operations** | Sum of unique deliveries, workflow executions, outbox events, and provider activity logs in the window | `webhook_deliveries`, `automation_executions`, `outbox_events`, `integration_activity_logs` | `createdAt` between `[from, to]` | Zero operations yields 100.0% default success rate with null latency. |
| **Overall Success Rate** | Percentage of completed operations without failure | Status filters on authoritative tables | `createdAt` between `[from, to]` | Clamped to `[0.0%, 100.0%]`, rounded to 1 decimal place. |
| **Period Comparison Delta** | Relative % change in operations and success rate compared to preceding period of equal duration | Prior window `[from - duration, from]` | `createdAt` between `[prevFrom, prevTo]` | Reported as `null` if the previous period had 0 operations. |
| **Unique Webhook Deliveries** | Distinct event-to-endpoint delivery records | `webhook_deliveries` (`id`, `delivery_id`) | `createdAt` between `[from, to]` | Retries and replays are NOT counted as unique deliveries. |
| **Total Delivery Attempts** | Sum of all HTTP delivery attempts across deliveries | `webhook_deliveries.attempt_count` | `createdAt` between `[from, to]` | Defaults to 1 if `attempt_count` is null or 0. |
| **Delivery Retry Attempts** | Overhead attempts beyond initial delivery attempt plus replays | `max(0, attempt_count - 1) + replay_count` | `createdAt` between `[from, to]` | Measures network and target endpoint flakiness. |
| **Webhook Latency (p50, p90, p95)** | Percentile elapsed delivery time | `completedAt - createdAt` in ms | `createdAt` between `[from, to]` | Only computed for deliveries where `completedAt` is non-null. |
| **Workflow Executions** | Number of rule execution runs | `automation_executions` (`id`) | `createdAt` between `[from, to]` | Grouped by `rule_id` and `action_type`. |
| **Workflow Duration** | Execution time elapsed | `completedAt - startedAt` in ms | `createdAt` between `[from, to]` | Calculated when both timestamps exist. |
| **Event Bus Publication** | Domain events appended to transactional outbox | `outbox_events` (`id`) | `createdAt` between `[from, to]` | Grouped by `event_type` and `aggregate_type`. |
| **Processing Delay** | Time between event occurrence and final processing | `processedAt - occurredAt` in ms | `createdAt` between `[from, to]` | Measures outbox backlog drain efficiency. |
| **AI Token Usage** | Consumed input/output tokens | `null` (unmeasured) | N/A | **Unmeasured:** Stateless OpenAI adapter does not persist token counts. Reported transparently as not tracked. |

---

## REST API Endpoints

All endpoints are mapped under `/api/v1/integrations/analytics` and require Spring Security authentication:

| Method | Endpoint | Query Parameters | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/overview` | `from`, `to`, `interval` | Aggregated KPI summary, period comparison, and subsystem breakdown |
| `GET` | `/timeseries` | `from`, `to`, `interval` | Time-bucketed operations, deliveries, executions, and latencies |
| `GET` | `/webhooks` | `from`, `to`, `endpointId` | Delivery counts, attempts, retries, dead letters, latency percentiles, destination breakdown |
| `GET` | `/workflows` | `from`, `to`, `ruleId` | Execution volume, success rate, duration, rule breakdown, action types |
| `GET` | `/eventbus` | `from`, `to`, `eventType` | Published/processed counts, processing delay, event and aggregate type distribution |
| `GET` | `/providers` | `from`, `to` | Configured instances, activity counts, last activity timestamp, OpenAI usage notice |
| `GET` | `/export` | `from`, `to` | Streams RFC 4180 CSV attachment with audited integration operations |

---

## Security, Multi-Tenancy & Governance

1. **Authentication:** All requests require `@AuthenticationPrincipal UserPrincipal principal`. Unauthenticated calls throw `AccessDeniedException`.
2. **Server-Side Identity:** User ID and tenant scope are strictly extracted from the authenticated principal (`principal.getId()`). Client-supplied user or tenant IDs are never trusted.
3. **Cross-Tenant Isolation:** When requesting analytics for specific entities (`endpointId`, `ruleId`), ownership is verified against `principal.getId()`. Non-owned resources yield uniform `404 Not Found` responses to prevent ID enumeration.
4. **Credential Masking:** No credentials, API keys, OAuth tokens, secrets, or raw request payloads are ever exposed in responses or exported CSV files.
5. **Bounded Windows:** Date ranges are clamped to a maximum of 90 days (`MAX_WINDOW_DAYS = 90`) to guard against database denial-of-service through unbounded aggregation queries.
6. **RFC 4180 CSV Escaping:** The CSV exporter escapes quotes, commas, and line breaks to prevent CSV injection or corruption when imported into spreadsheets.

---

## Verification & Test Results

All functionality is covered by automated unit and controller tests:
- `IntegrationAnalyticsServiceTest`: 11 tests covering KPI calculations, empty datasets, zero denominators, period deltas, retry vs unique counting, latency percentiles, cross-tenant isolation, AI provider transparency, and CSV export.
- `IntegrationAnalyticsControllerTest`: 8 tests verifying all 7 REST endpoints, ApiResponse wrapping, CSV attachment headers, parameter binding, and unauthenticated access rejection.
- Regression suite: 39 tests passing across Module 23 (Integration Health) and Module 24 (Integration Analytics).
