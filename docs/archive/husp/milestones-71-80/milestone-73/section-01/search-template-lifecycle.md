# Search Template Lifecycle & Blueprint Management

## 1. Overview

Search Templates provide standardized, reusable search configurations that can be maintained, shared across recruiting cohorts, and executed on demand.

---

## 2. Template Structure

Each template maintains:
- `id`: Unique UUID identifier.
- `name`: User-facing template title (e.g., "Senior Java Backend Engineer Requisition").
- `description`: Usage context and guidelines for the recruitment team.
- `category`: Functional taxonomy (`ENGINEERING`, `PRODUCT`, `EXECUTIVE`, `DATA_AI`, `GENERAL`).
- `defaultDomain`: Primary target entity (`CANDIDATE`, `JOB`, `COMPANY`, `DOCUMENT`).
- `targetRoleTitle`: Optional standardized job title target.
- `tags`: Tag array for multi-dimensional filtering (e.g. `["java", "spring-boot", "high-priority"]`).
- `criteria`: Canonical `SavedSearchCriteriaDto` capturing query, location, skills, experience, and work modes.
- `version`: Monotonically increasing revision counter.
- `executionCount`: Telemetry counter incremented upon every execution.
- `lastExecutedAt`: Timestamp of the most recent execution.

---

## 3. Lifecycle Operations

1. **Creation (`POST /api/v1/search/templates`)**:
   - Validates required fields (`name`, `category`, `criteria`).
   - Initializes `version = 1`, `executionCount = 0`.
   - Associates tenant identity (`user_id`, `company_id`).

2. **Modification (`PUT /api/v1/search/templates/{id}`)**:
   - Updates mutable metadata and criteria.
   - Automatically increments `version` (e.g., v1 -> v2).
   - Preserves historical execution telemetry.

3. **Duplication (`POST /api/v1/search/templates/{id}/duplicate`)**:
   - Deep-clones the template criteria and tags.
   - Sets name to `<Original Name> (Copy)` or provided custom name.
   - Resets `version = 1`, `executionCount = 0`, `lastExecutedAt = null`.

4. **Execution (`POST /api/v1/search/templates/{id}/execute`)**:
   - Increments `executionCount` and updates `lastExecutedAt`.
   - Invokes search engine with template criteria.
   - Automatically records a new entry in Search Execution History with source `TEMPLATE_EXECUTION`.

5. **Saved Search / Alert Bridge (`POST /api/v1/search/templates/{id}/create-saved-search`)**:
   - Bridges to Module 72 Saved Searches without code or database duplication.
   - Allows configuring automated search alerts (frequency: `DAILY`, `WEEKLY`, `INSTANT`).

