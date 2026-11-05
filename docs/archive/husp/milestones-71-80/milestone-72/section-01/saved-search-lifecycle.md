# HirrApp Unified Search Platform (HUSP) — Module 72
## Saved Search Lifecycle Specification

### 1. Overview

The saved search lifecycle manages the creation, configuration, execution, updating, duplication, and deletion of structured search definitions across all HUSP search domains (`JOB`, `CANDIDATE`, `COMPANY`, `POST`).

### 2. State Machine & Transitions

```
               +--------------------------------------+
               |               Draft                  |
               +------------------+-------------------+
                                  | POST /api/v1/search/saved
                                  v
+------------------->+-------------------------+<---------------------+
|                    |         ACTIVE          |                      |
|                    +------------+------------+                      |
|                                 |                                   |
|       PATCH /alert (enable)     | PATCH /alert (disable)            |
|       or update alertEnabled    | or consecutive errors             |
|                                 v                                   |
|                    +-------------------------+                      |
|                    |         PAUSED          |                      |
+--------------------+-------------------------+----------------------+
                                  |
                                  | DELETE /api/v1/search/saved/{id}
                                  v
                     +-------------------------+
                     |         DELETED         |
                     | (Cascades Ledgers)      |
                     +-------------------------+
```

### 3. Lifecycle Operations

#### A. Creation (`POST /api/v1/search/saved`)
- Requires authenticated user (`UserPrincipal`).
- Validates non-empty `name` (maximum 120 characters) and structured `searchDefinition` object.
- Prevents raw OpenSearch queries, SQL fragments, or script injection.
- Domain defaults to `JOB` if omitted, or must be one of `JOB`, `CANDIDATE`, `COMPANY`, `POST`.
- Initializes `executionCount = 0`, `version = 0`, and calculates `nextExecutionAt` if `alertEnabled == true`.

#### B. Execution (`POST /api/v1/search/saved/{id}/execute`)
- Increments `executionCount`.
- Updates `lastExecutedAt = LocalDateTime.now()`.
- Runs search query against HUSP search orchestration engine (`CandidateSearchService`).
- Returns matched items, facets, and execution metadata without dispatching notifications.

#### C. Modification (`PUT /api/v1/search/saved/{id}`)
- Validates ownership (`owner_user_id == currentUserId`).
- Updates `name`, `description`, structured criteria, and alert parameters.
- Re-evaluates `nextExecutionAt` if alert cadence changed.

#### D. Duplication (`POST /api/v1/search/saved/{id}/duplicate`)
- Copies structured search criteria.
- Names the copy `"{original_name} (Copy)"` or accepts explicit query param `name`.
- Resets execution metrics (`executionCount = 0`, `lastExecutedAt = null`).
- Sets `alertEnabled = false` by default so users explicitly configure notifications for clones.

#### E. Deletion (`DELETE /api/v1/search/saved/{id}`)
- Verifies ownership and tenant boundaries.
- Cascades deletion:
  1. Deletes records from `search_alert_deliveries`.
  2. Deletes records from `search_alert_execution_history`.
  3. Deletes parent record from `search_saved_searches`.

