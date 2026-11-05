# Hirr Unified Search Platform (HUSP) — Module 73
## Mandatory Pre-Implementation Repository & Architecture Audit

### 1. Audit Overview & Scope

- **Module**: HUSP Module 73 — Advanced Search History and Search Template Management
- **Auditor**: Principal Search Platform Architect, Senior Java 21/Spring Boot Engineer, PostgreSQL Engineer, Redis Engineer, Security Engineer, Enterprise Frontend Engineer
- **Date**: 2026-11-02
- **Objective**: Conduct a comprehensive code audit of HUSP Modules 1–72, existing search execution lifecycles, persistence models, Redis caching, authorization/tenant boundaries, and frontend search components before implementing Module 73.

---

### 2. Status of Preceding HUSP Modules (Modules 1–72)

| Module Range | Subsystem | Actual Repository Status | Integration Points for Module 73 |
|:---|:---|:---:|:---|
| **Modules 01–20** | Search Foundation, Ingestion, & Schema | **VERIFIED** | OpenSearch index mappings, canonical documents (`JobSearchResultDto`, `CandidateSearchResultDto`), entity types (`JOB`, `CANDIDATE`, `COMPANY`, `POST`). |
| **Modules 21–30** | Ranking, Normalization, & Deduplication | **VERIFIED** | Canonical relevance score normalization ($[0.0, 100.0]$), deterministic tie-breaking, stable entity identifiers. |
| **Modules 31–45** | Frontend Search UX, History & Suggestions | **VERIFIED** | Basic `RecentSearchDto` and `UserSearchHistory` table (string-only query log from Module 33). Needs upgrade to comprehensive, structured execution history with filtering, date range, status, and re-execution. |
| **Modules 46–60** | Analytics, Governance, & Health Observability | **VERIFIED** | Audit logging, structured metrics, telemetry correlation IDs (`W3CTraceContext`). History recording must remain decoupled from operational telemetry. |
| **Modules 61–65** | Boolean, NLP, Query Builder, Context, & Dynamic Filters | **VERIFIED** | `QueryBuilderCompilerAndValidator`, `ConditionGroupDto`, `ConditionRuleDto`, dynamic filter criteria compilation, structured JSON search expressions. Reusable in templates! |
| **Modules 66–70** | Skill Matching, Eligibility, Explanations, & Comparison | **VERIFIED** | Deterministic skill gap analysis, experience/education validation, comparative insights matrix. Template criteria re-execution feeds into these engines. |
| **Module 71** | Personalized Search Preferences & Relevance Optimization | **VERIFIED** | `UserSearchPreferences` entity, `PersonalizedRelevanceOptimizer`, bounded additive score boosting ($\le 20.0$ pts). Re-execution of history and templates must apply caller's current personalization. |
| **Module 72** | Saved Searches & Automated Alerts Engine | **VERIFIED** | `SavedSearch` entity, `search_saved_searches` table, `SavedSearchCriteriaDto`, `SearchAlertDelivery`, `SearchAlertExecutionHistory`, `SearchAlertScheduler`. Templates can initialize a saved search via Module 72 without duplicating the alert scheduler! |

---

### 3. Search History Architecture Audit

1. **Current State (Module 33 Baseline)**:
   - Table `user_search_histories`: stores `id`, `user_id`, `query` (simple string), `category`, `created_at`.
   - Lacks execution reference (`execution_id`), tenant context, structured search definitions, applied filters, sort parameters, result counts, duration, and execution statuses (`SUCCESS`, `FAILED`, `CANCELLED`).
   - Lacks search-within-history, date filtering, status filtering, and structured re-execution.
2. **Module 73 Target State**:
   - Introduce `search_execution_history` table (or upgrade persistence) to store comprehensive execution logs.
   - Capture `execution_id`, `user_id`, `tenant_id`, `domain`, `title`, `query_text`, `query_definition_json`, `filters_summary`, `sort`, `executed_at`, `status`, `result_count`, `duration_ms`, `source`, `schema_version`.
   - Prevent recording autocomplete keystrokes; record only genuine search submissions.
   - Enforce bounded retention (configurable, default 90 days / max 200 entries per user).
   - Support safe re-execution: load structured criteria, re-validate fields, re-verify caller permissions and current tenant boundaries, apply Module 71 personalization, execute search, and append a new execution history entry.

---

### 4. Search Template Architecture Audit

1. **Current State**:
   - No search template engine exists in the repository.
   - Module 63 has query builder saved expressions, and Module 72 has individual saved searches with automated alerts.
2. **Distinction: Templates vs Saved Searches**:
   - **Saved Searches (Module 72)**: User-specific saved search instances with automated background alert schedules (`EVERY_15_MINUTES`, `HOURLY`, etc.), delivery deduplication ledgers, and notification dispatch.
   - **Search Templates (Module 73)**: Reusable starter configurations and presets (e.g. "Senior Java Engineer Search", "Remote React Frontend Developer"), categorized, tagged, versioned, and organizable.
   - **Bridge without Duplication**: Users can execute a template or convert a template directly into a Module 72 saved search by delegating to `SavedSearchService.createSavedSearch`. No second alert scheduler or duplicate delivery ledger is created.

---

### 5. Persistence Architecture Plan

1. **PostgreSQL Migration**: `V138_1__search_history_and_search_templates.sql`
   - `search_execution_histories`:
     - `id BIGSERIAL PRIMARY KEY`
     - `execution_id VARCHAR(64) NOT NULL UNIQUE`
     - `user_id BIGINT NOT NULL`
     - `tenant_id BIGINT NOT NULL DEFAULT 0`
     - `domain VARCHAR(50) NOT NULL DEFAULT 'JOB'`
     - `title VARCHAR(255)`
     - `query_text VARCHAR(500)`
     - `query_definition_json TEXT NOT NULL`
     - `filters_summary VARCHAR(1000)`
     - `sort_criteria VARCHAR(100)`
     - `status VARCHAR(50) NOT NULL DEFAULT 'SUCCESS'`
     - `result_count INT NOT NULL DEFAULT 0`
     - `duration_ms BIGINT NOT NULL DEFAULT 0`
     - `source VARCHAR(50) NOT NULL DEFAULT 'DIRECT_SEARCH'`
     - `schema_version INT NOT NULL DEFAULT 1`
     - `executed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP`
     - Indexes: `(user_id, executed_at DESC)`, `(user_id, domain)`, `(user_id, status)`, `(execution_id)`.
   - `search_templates`:
     - `id BIGSERIAL PRIMARY KEY`
     - `template_id VARCHAR(64) NOT NULL UNIQUE`
     - `user_id BIGINT NOT NULL`
     - `tenant_id BIGINT NOT NULL DEFAULT 0`
     - `name VARCHAR(255) NOT NULL`
     - `description VARCHAR(1000)`
     - `category VARCHAR(100) NOT NULL DEFAULT 'GENERAL'`
     - `tags_json TEXT` (JSON array of strings)
     - `domain VARCHAR(50) NOT NULL DEFAULT 'JOB'`
     - `query_definition_json TEXT NOT NULL`
     - `schema_version INT NOT NULL DEFAULT 1`
     - `usage_count INT NOT NULL DEFAULT 0`
     - `last_used_at TIMESTAMP`
     - `version BIGINT NOT NULL DEFAULT 0`
     - `created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP`
     - `updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP`
     - Indexes: `(user_id, category)`, `(user_id, domain)`, `(template_id)`.

2. **Microservice Parity**:
   - Update `services/hyrrapp-search-service/src/main/resources/schema.sql` with identical table definitions.

---

### 6. Frontend Audit

1. **Files**:
   - `frontend/app/user/search/search.html`: Contains search page layout and existing modals. Needs Search History Workspace Modal (`#srch-history-modal`) and Search Templates Workspace Modal (`#srch-templates-modal` + `#srch-template-editor-modal`).
   - `frontend/app/user/search/search.api.js`: Add API client methods for Search History and Search Templates.
   - `frontend/app/user/search/search.css`: Add styles for history cards, template cards, tags, category badges, execution actions.
   - `frontend/app/user/search/search.js`: Add handlers for history filtering, re-execution, deletion, clearing, template CRUD, template execution, and template-to-saved-search bridge.

---

### 7. Action Plan & Next Steps

1. Create database migration `V138_1__search_history_and_search_templates.sql` and update `schema.sql` in search service.
2. Implement backend entities, DTOs, repositories, services, and REST controllers in both monolith and `hyrrapp-search-service`.
3. Integrate with Module 72 (`SavedSearchService`) for template-to-saved-search conversion.
4. Implement frontend UI components, API methods, and scripts.
5. Create automated test suites for frontend and backend.
6. Verify all 25 acceptance criteria.

