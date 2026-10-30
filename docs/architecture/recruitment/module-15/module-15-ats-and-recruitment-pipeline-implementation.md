# Module 15 — ATS and Recruitment Pipeline Implementation

## 1. Executive Summary

Module 15 establishes a centralized, high-performance Applicant Tracking System (ATS) and Recruitment Pipeline Management workspace in HirrApp. Built strictly on top of canonical domain models (`JobApplication`, `ApplicationStatus`) and the authoritative Module 14 `ApplicationLifecycleEngine`, this module enables recruiters, hiring managers, and company administrators to discover, filter, inspect, assign, and transition applications across all active jobs within their multi-tenant company boundary.

---

## 2. Core Architecture & Design Principles

1. **One Authoritative Application Record**:
   - The ATS does not create a parallel candidate or application table. It operates directly as an query, aggregation, and action layer over the canonical `job_applications` entity.
2. **Authoritative Lifecycle Delegation**:
   - Every status progression, stage advance, rollback, and rejection routes through `ApplicationLifecycleEngine.executeTransition(...)`.
   - Direct status mutations in ATS controllers and pipeline services have been eliminated.
3. **Multi-Tenant Boundary Enforcement**:
   - Recruiter operations are scoped by company ownership resolved via `ApplicationRecruiterAuthorization`.
   - Access attempts across company boundaries return HTTP 403 Forbidden.
4. **Optimistic Concurrency & Auditability**:
   - Client requests include `expectedVersion` headers/fields, preventing concurrent update overwrites.
   - Status transitions append immutable audit rows to `application_status_history` and emit outbox events.
5. **Operational Real-Time Metrics**:
   - Metrics are computed directly from the canonical database using efficient aggregate queries, avoiding full-table memory loads.

---

## 3. Implemented Components

### 3.1 Backend Service Layer
- **`com.hyrrapp.modules.application.service.AtsService`**: Contract for ATS discovery, operational metrics, recruiter assignments, and bulk operations.
- **`com.hyrrapp.modules.application.service.impl.AtsServiceImpl`**: Implements ATS specifications, tenant verification, and bulk execution with partial-success semantics.
- **`com.hyrrapp.modules.application.specification.AtsApplicationSpecification`**: Dynamic JPA specification for keywords, canonical status, recruiter assignment, and date ranges.
- **`com.hyrrapp.modules.application.service.impl.RecruitmentPipelineServiceImpl`**: Refactored `moveApplicationStage` to route through `ApplicationLifecycleEngine`.

### 3.2 Backend Controller Layer
- **`com.hyrrapp.modules.application.controller.RecruiterJobApplicationController`**:
  - `GET /api/recruiter/applications`: Search, filter, sort, and paginate applications.
  - `GET /api/recruiter/applications/{id}`: Detailed application profile.
  - `GET /api/recruiter/applications/metrics`: Operational pipeline metrics.
  - `POST /api/recruiter/applications/{id}/assign`: Assign recruiter to application.
  - `POST /api/recruiter/applications/{id}/unassign`: Unassign recruiter.
  - `POST /api/recruiter/applications/bulk/status`: Bulk status transition.
  - `POST /api/recruiter/applications/bulk/assign`: Bulk recruiter assignment.

### 3.3 Frontend Integration
- **`src/main/resources/static/app/recruiter/applications/applications.api.js`**: API client for search, metrics, single and bulk actions.
- **`src/main/resources/static/app/recruiter/applications/applications.html`**: ATS workspace UI with metrics summary cards, status tabs, search filter bar, bulk action toolbar, applications table, and action modals.
- **`src/main/resources/static/app/recruiter/applications/applications.js`**: Vanilla JavaScript controller handling debounced search, tab filtering, bulk selection, modal workflows, and pagination.
- **`src/main/resources/static/app/recruiter/applications/applications.css`**: Design-system aligned styling for metrics, bulk toolbar, status badges, and modals.

