# HirrApp Unified Search Platform (HUSP) — Module 72
## System Architecture: Saved Searches and Automated Search Alerts

### 1. Architectural Overview

Module 72 establishes an enterprise-grade, deterministic saved search lifecycle and automated search alert infrastructure within HirrApp Unified Search Platform (HUSP). It provides authenticated recruitment platform users (candidates, recruiters, hiring managers, company administrators) with the ability to persist structured search criteria, execute saved searches on demand, configure automated background alerts across multiple cadence tiers (`EVERY_15_MINUTES`, `HOURLY`, `DAILY`, `WEEKLY`), reliably detect newly indexed matching documents without duplicates, and receive auditable multi-channel notifications (in-app and email).

```
   +-------------------------------------------------------------------------------+
   |                             HUSP Presentation Layer                           |
   |   [Save Search Modal]   [Saved Searches Workspace]   [Alert History Modal]    |
   +---------------------------------------+---------------------------------------+
                                           | REST JSON (/api/v1/search/saved)
                                           v
   +-------------------------------------------------------------------------------+
   |                             Controller Layer                                  |
   |              com.hyrrapp.modules.search.controller.SavedSearchController      |
   +---------------------------------------+---------------------------------------+
                                           | Delegated invocation
                                           v
   +-------------------------------------------------------------------------------+
   |                         SavedSearchService Engine                             |
   |  - Search Definition Validation & Sanitization                                |
   |  - Cadence Next-Run Scheduling (Every 15m, Hourly, Daily, Weekly)             |
   |  - Execution Audit Ledger Tracking                                            |
   +-----+-------------------------+-------------------------+---------------------+
         |                         |                         |
         v                         v                         v
+------------------+     +-------------------+     +------------------+
| CandidateSearch  |     | SearchAlert       |     |  Notification    |
| Service (HUSP)   |     | Delivery Ledger   |     |  Service         |
| Match Retrieval  |     | (Deduplication)   |     |  Dispatch        |
+------------------+     +-------------------+     +------------------+
         ^                         ^                         ^
         |                         |                         |
+--------+-------------------------+-------------------------+--------+
|                   SearchAlertScheduler Background Worker            |
|       - Distributed Redis Lock: husp:alert:lock:{savedSearchId}     |
|       - Idempotent Batch Execution                                  |
+---------------------------------------------------------------------+
```

### 2. Core Architectural Components

1. **SavedSearch Entity & Repository**:
   - Persists versioned search definitions in canonical JSON (`searchDefinitionJson`), ensuring no raw OpenSearch DSL is accepted.
   - Enforces optimistic concurrency (`@Version`) and tenant isolation (`tenant_id`, `owner_user_id`).
   - Indexed for high-throughput scheduler sweeps (`domain`, `alert_enabled`, `next_execution_at`).

2. **SearchAlertDelivery Ledger**:
   - Provides an append-only deduplication record (`search_alert_deliveries`).
   - Enforces unique constraint on `(saved_search_id, result_id)` and an `idempotency_key` ensuring a candidate or job is delivered at most once per saved search.

3. **SearchAlertExecutionHistory**:
   - Immutable audit trail (`search_alert_execution_history`) recording every manual and automated alert run.
   - Captures start/end timestamps, duration in ms, total matches found, new results count, notification dispatch status, and error diagnostics.

4. **SearchAlertScheduler**:
   - High-throughput `@Scheduled` worker sweeping due alerts (`next_execution_at <= NOW()`).
   - Obtains Redis distributed lock (`husp:alert:lock:{id}`) with 5-minute TTL before evaluating, preventing multi-instance race conditions in clustered deployments.

5. **Notification Service Integration**:
   - Integrates with HirrApp's unified `NotificationService` via `CreateNotificationCommand`.
   - Uses `NotificationType.SYSTEM_ALERT` and `RelatedResourceType.SEARCH_ALERT`.
   - Implements idempotent notification delivery keys: `search_alert_{savedSearchId}_{executionId}`.

