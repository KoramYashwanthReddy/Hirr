# Hirr Unified Search Platform (HUSP) — Module 72
## Mandatory Pre-Implementation Repository & Architecture Audit

### 1. Audit Overview & Scope

- **Module**: HUSP Module 72 — Saved Searches and Automated Search Alerts
- **Auditor**: Principal Search Platform Architect, Senior Java 21/Spring Boot Engineer, Notification Systems Engineer
- **Date**: 2026-11-02
- **Objective**: Verify existing implementations across HUSP Modules 1–71, persistence mechanisms, notification infrastructure, scheduling systems, and frontend components to ensure Module 72 seamlessly integrates without introducing duplicate architectures.

---

### 2. Status of Preceding HUSP Modules (Modules 1–71)

| Module Range | Subsystem | Actual Repository Status | Integration Points for Module 72 |
|:---|:---|:---:|:---|
| **Modules 01–20** | Search Foundation, Ingestion, & Schema | **VERIFIED** | OpenSearch index mappings, canonical documents (`JobSearchResultDto`, `CandidateSearchResultDto`), entity types (`JOB`, `CANDIDATE`, `COMPANY`, `POST`). |
| **Modules 21–30** | Ranking, Normalization, & Deduplication | **VERIFIED** | Canonical relevance score normalization ($[0.0, 100.0]$), deterministic tie-breaking, stable entity identifiers. |
| **Modules 31–45** | Frontend Search UX & Role Authorization | **VERIFIED** | `search.html`, `search.css`, `search.js`, `search.api.js`, role-based search filtering, WCAG 2.1 AA keyboard/screen reader compliance. |
| **Modules 46–60** | Analytics, Governance, & Health Observability | **VERIFIED** | Audit logging, structured metrics, telemetry correlation IDs (`W3CTraceContext`). |
| **Modules 61–65** | Boolean, NLP, Query Builder, Context, & Dynamic Filters | **VERIFIED** | `QueryBuilderCompilerAndValidator`, `ConditionGroupDto`, `ConditionRuleDto`, dynamic filter criteria compilation, structured JSON search expressions. |
| **Modules 66–70** | Skill Matching, Eligibility, Explanations, & Comparison | **VERIFIED** | Deterministic skill gap analysis, experience/education validation, comparative insights matrix. |
| **Module 71** | Personalized Search Preferences & Relevance Optimization | **VERIFIED** | `UserSearchPreferences` entity, `PersonalizedRelevanceOptimizer`, bounded additive score boosting ($\le 20.0$ pts), precedence rules where explicit queries strictly override preferences. |

---

### 3. Notification Infrastructure Audit

1. **Existing Service**:
   - `NotificationService` (`com.hyrrapp.modules.notification.service.NotificationService`) and implementation `NotificationServiceImpl`.
   - Handles in-app notification creation, unread counting, user delivery, and preference enforcement.
2. **Notification Commands**:
   - `CreateNotificationCommand`: supports `userId`, `type` (`NotificationType`), `title`, `message`, `relatedResourceType` (`RelatedResourceType`), `relatedResourceId`, and `idempotencyKey`.
3. **Notification Types**:
   - `NotificationType.JOB_ALERT` and `NotificationType.GENERAL` are already present in the canonical enum.
   - `RelatedResourceType.JOB_ALERT` is available.
4. **Idempotency**:
   - Built-in `idempotencyKey` prevents duplicate notifications from being created or delivered when background retries occur.

---

### 4. Background Job & Scheduling Infrastructure Audit

1. **Existing Schedulers**:
   - `JobAlertScheduler` (`com.hyrrapp.modules.user.service.JobAlertScheduler`): Module 23 legacy scheduler evaluated simple keyword job alerts via `@Scheduled(fixedDelayString = "${hyrrapp.jobs.alerts.evaluation-interval-ms:300000}")`.
   - Spring `@Scheduled` is enabled and widely used across billing, automation, and calendar modules.
2. **Distributed Coordination & Locking**:
   - Redis `RedisTemplate<String, Object>` is available in both monolith and search-service.
   - Lease/lock key pattern: `husp:alert:lock:{savedSearchId}` with 5-minute TTL.

---

### 5. Persistence Architecture Audit

1. **Database**: PostgreSQL with Spring Data JPA.
2. **Schema Verification**:
   - Table `search_saved_queries` in `hyrrapp-search-service` (Module 63) stored raw query builder condition trees.
   - Monolith `CandidateSearchController` used a temporary in-memory `ConcurrentHashMap` for `/saved-queries`.
   - **Action Required for Module 72**:
     - Introduce canonical PostgreSQL migration `V137_1__saved_searches_and_automated_search_alerts.sql` with:
       1. `search_saved_searches`: authoritative table for saved searches, versioning, alert scheduling, and metadata.
       2. `search_alert_deliveries`: audit ledger tracking previously delivered result IDs per saved search to eliminate duplicate notifications.
       3. `search_alert_execution_history`: execution log capturing runs, status, match counts, and error causes.
     - Mirror schema into `services/hyrrapp-search-service/src/main/resources/schema.sql`.

---

### 6. Frontend Audit

1. **Files**:
   - `frontend/app/user/search/search.html`: Has toolbar trigger `#srch-btn-open-saved`, left sidebar `#srch-toggle-alert`, and legacy `#srch-saved-queries-modal`.
   - `frontend/app/user/search/search.api.js`: Exports API endpoints for search.
   - `frontend/app/user/search/search.css`: Styles search page and modal cards.
   - `frontend/app/user/search/search.js`: Event listeners, modal lifecycle, and rendering.
2. **Action Required**:
   - Add unified "Save Current Search" dialog (`#srch-save-search-modal`) allowing users to name the search, add a description, configure alert frequency (`EVERY_15_MINUTES`, `HOURLY`, `DAILY`, `WEEKLY`), and preview criteria.
   - Upgrade `#srch-saved-queries-modal` into the comprehensive **Saved Searches & Alerts Workspace Modal** (`#srch-saved-searches-modal`):
     - View saved searches with status badges, alert toggles, next execution times.
     - Actions: Run/Open, Edit, Duplicate, Delete, View History, Trigger Evaluation Now.
   - Add **Alert Execution History Modal** (`#srch-alert-history-modal`) displaying timestamped execution records and delivered match counts.

---

### 7. Reusability & Zero-Duplication Plan

- **Search Execution**: Reuses existing `SearchService.search(...)` in monolith and `UnifiedSearchExecutionPort` / `SearchRelevanceRankingEngine` in search-service.
- **Personalization**: Reuses Module 71's `PersonalizedRelevanceOptimizer` so saved searches executed in background can apply user preferences without violating explicit query precedence.
- **Notifications**: Reuses existing `NotificationService.createNotification(...)`.
- **No Duplicate Microservices or LLMs**: Strictly adheres to deterministic Java 21 architecture.

