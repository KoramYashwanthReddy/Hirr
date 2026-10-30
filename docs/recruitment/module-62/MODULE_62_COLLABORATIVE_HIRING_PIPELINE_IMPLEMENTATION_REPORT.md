# MODULE 62: Collaborative Hiring Pipeline, Candidate Workflow & Subscription Entitlement Management — Implementation Report

## Executive Summary

Module 62 delivers a production-grade, enterprise-scale **Collaborative Hiring Pipeline, Candidate Workflow & Subscription Entitlement Management System** for HirrApp. Designed for cross-functional recruitment teams comprising Recruiters, Hiring Managers, Interviewers, and Company Admins, this module elevates hiring execution through unified visibility, multi-assignee candidate ownership, candidate tags, next action/SLA tracking with overdue detection, team vs private collaboration discussions, follow-up task management, a consolidated chronological application timeline, and safe, quota-gated bulk operations.

The module natively adheres to HirrApp's architectural standards (Java 21, Spring Boot 3, Spring Data JPA/Hibernate, PostgreSQL, Spring Security JWT, and Vanilla HTML/CSS/JavaScript) while binding directly to the centralized **Subscription Feature Catalog & Entitlement Registry** established in Modules 56–60.

---

## 1. Architectural Overview & Database Schema

### 1.1 Database Migration: `V123_1__collaborative_hiring_pipeline_and_candidate_workflow.sql`

The database schema preserves existing relational structures while adding high-efficiency tracking and collaborative capabilities:

1. **`job_applications` Table Enhancements:**
   - `assigned_hiring_manager_id` (`BIGINT`, foreign key to `users(id)` ON DELETE SET NULL): Dedicated hiring manager owner alongside the existing `assigned_recruiter_id`.
   - `hiring_manager_assigned_at` (`TIMESTAMP WITH TIME ZONE`): Timestamp recording when the hiring manager was linked.
   - `hiring_manager_assigned_by_id` (`BIGINT`, foreign key to `users(id)` ON DELETE SET NULL): Audit reference to the user performing the assignment.
   - `candidate_tags` (`TEXT`): Comma-separated normalized tags (e.g., `high-priority,frontend,starred`) enabling instantaneous filtering and cohort identification.
   - `next_action` (`VARCHAR(255)`): Concise next action requirement (e.g., `Review portfolio`, `Schedule technical round`).
   - `next_action_due_at` (`TIMESTAMP WITH TIME ZONE`): Explicit deadline for SLA tracking and automated overdue detection.

2. **Indexes on `job_applications`:**
   - `idx_job_applications_hiring_mgr (assigned_hiring_manager_id)`
   - `idx_job_applications_next_due (next_action_due_at)`

3. **`application_collaboration_comments` Table:**
   - Secure internal collaborative discussions for hiring teams. Strictly excluded from candidate access.
   - Columns:
     - `id` (`BIGSERIAL PRIMARY KEY`)
     - `application_id` (`BIGINT NOT NULL REFERENCES job_applications(id) ON DELETE CASCADE`)
     - `company_id` (`BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE`)
     - `author_id` (`BIGINT NOT NULL REFERENCES users(id) ON DELETE RESTRICT`)
     - `author_role` (`VARCHAR(50) NOT NULL`): Role snapshot at time of writing (e.g., `RECRUITER`, `HIRING_MANAGER`).
     - `content` (`TEXT NOT NULL`)
     - `visibility` (`VARCHAR(30) NOT NULL DEFAULT 'TEAM'`): `TEAM` (visible to all authorized company team members) or `PRIVATE` (visible only to the author and company admins/owners).
     - `created_at`, `updated_at` (`TIMESTAMP WITH TIME ZONE NOT NULL`)
   - Indexes:
     - `idx_app_comments_app_created (application_id, created_at)`
     - `idx_app_comments_company (company_id)`

4. **`application_followup_tasks` Table:**
   - Structured follow-up items with assignees, priorities, deadlines, and completion lifecycle.
   - Columns:
     - `id` (`BIGSERIAL PRIMARY KEY`)
     - `application_id` (`BIGINT NOT NULL REFERENCES job_applications(id) ON DELETE CASCADE`)
     - `company_id` (`BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE`)
     - `assigned_to_id` (`BIGINT REFERENCES users(id) ON DELETE SET NULL`)
     - `created_by_id` (`BIGINT NOT NULL REFERENCES users(id) ON DELETE RESTRICT`)
     - `task_title` (`VARCHAR(255) NOT NULL`)
     - `description` (`TEXT`)
     - `due_at` (`TIMESTAMP WITH TIME ZONE`)
     - `priority` (`VARCHAR(20) NOT NULL DEFAULT 'MEDIUM'`): `LOW`, `MEDIUM`, `HIGH`, `URGENT`.
     - `status` (`VARCHAR(30) NOT NULL DEFAULT 'PENDING'`): `PENDING`, `IN_PROGRESS`, `COMPLETED`, `CANCELLED`.
     - `completed_at` (`TIMESTAMP WITH TIME ZONE`)
     - `completed_by_id` (`BIGINT REFERENCES users(id) ON DELETE SET NULL`)
     - `created_at`, `updated_at` (`TIMESTAMP WITH TIME ZONE NOT NULL`)
   - Indexes:
     - `idx_app_tasks_app_status (application_id, status)`
     - `idx_app_tasks_assigned_due (assigned_to_id, due_at)`
     - `idx_app_tasks_company (company_id)`

5. **Canonical DDL Synchronization:**
   - All enhancements and new tables were permanently synchronized into `src/main/resources/schema.sql`.

---

## 2. Centralized Subscription Feature Catalog & Plan Capabilities (Modules 56–60)

Module 62 binds directly to the canonical subscription architecture without introducing disconnected hardcoded role checks:

### 2.1 Feature Catalog Registration (`billing_feature_catalog`)

| Feature Key | Feature Name | Value Type | Description |
| :--- | :--- | :--- | :--- |
| `recruiter.pipeline.collaborative_workspace` | Collaborative Pipeline Workspace | `BOOLEAN` | Core Kanban & list hiring pipeline workspace |
| `recruiter.pipeline.advanced_filters` | Advanced Pipeline Filtering | `BOOLEAN` | Multi-attribute search by recruiter, HM, tags & overdue SLA |
| `recruiter.pipeline.internal_comments` | Internal Collaborative Comments | `BOOLEAN` | Team and private candidate discussion notes |
| `recruiter.pipeline.followup_tasks` | Candidate Follow-up Tasks | `BOOLEAN` | Task management with assignees, priorities and deadlines |
| `recruiter.pipeline.bulk_operations` | Pipeline Bulk Operations | `BOOLEAN` | Bulk stage move, bulk assignments, bulk tags & tasks |
| `recruiter.pipeline.bulk_batch_limit` | Bulk Action Batch Limit | `NUMERIC` | Maximum applications processed per bulk execution |

### 2.2 Usage Metric Registration (`billing_usage_metrics`)

| Metric Code | Metric Name | Category | Aggregation Method | Unit |
| :--- | :--- | :--- | :--- | :--- |
| `company.pipeline.bulk_operations_executed` | Pipeline Bulk Operations Executed | `ATS` | `COUNT` | `operations` |

### 2.3 Tiered Plan Configurations (`billing_plan_capabilities`)

- **Plan 8 (Employer Starter):**
  - `recruiter.pipeline.collaborative_workspace` = `true`
  - `recruiter.pipeline.advanced_filters` = `false`
  - `recruiter.pipeline.internal_comments` = `false`
  - `recruiter.pipeline.followup_tasks` = `false`
  - `recruiter.pipeline.bulk_operations` = `false`
  - `recruiter.pipeline.bulk_batch_limit` = `10`
- **Plan 9 (Employer Enterprise):**
  - `recruiter.pipeline.collaborative_workspace` = `true`
  - `recruiter.pipeline.advanced_filters` = `true`
  - `recruiter.pipeline.internal_comments` = `true`
  - `recruiter.pipeline.followup_tasks` = `true`
  - `recruiter.pipeline.bulk_operations` = `true`
  - `recruiter.pipeline.bulk_batch_limit` = `100`

---

## 3. Backend Implementation & Service Architecture

### 3.1 Domain Enums & Entities
- **Enums**: `TaskPriority` (`LOW`, `MEDIUM`, `HIGH`, `URGENT`), `FollowupTaskStatus` (`PENDING`, `IN_PROGRESS`, `COMPLETED`, `CANCELLED`), `CommentVisibility` (`TEAM`, `PRIVATE`).
- **Entities**:
  - `ApplicationCollaborationComment` (`@Entity`, `@Table(name = "application_collaboration_comments")`)
  - `ApplicationFollowupTask` (`@Entity`, `@Table(name = "application_followup_tasks")`)
  - `JobApplication` updated with JPA relationships: `@ManyToOne User assignedHiringManager`, `candidateTags`, `nextAction`, `nextActionDueAt`, etc.

### 3.2 Repositories
- `ApplicationCollaborationCommentRepository`:
  - `findByCompanyIdAndApplicationIdOrderByCreatedAtAsc(Long companyId, Long applicationId)`
  - `countByCompanyIdAndApplicationId(Long companyId, Long applicationId)`
- `ApplicationFollowupTaskRepository`:
  - `findByCompanyIdAndApplicationIdOrderByDueAtAsc(Long companyId, Long applicationId)`
  - `countByCompanyIdAndApplicationIdAndStatus(Long companyId, Long applicationId, FollowupTaskStatus status)`

### 3.3 Core Service: `CandidateCollaborationServiceImpl`
- **Hiring Manager Assignment**: Validates recruiter authorization, verifies tenant consistency, assigns hiring manager, and updates audit timestamps.
- **Candidate Tags & Next Actions**: Normalizes comma-separated tags, persists next action descriptions and due dates. Computes `overdue` dynamically (`dueAt.isBefore(LocalDateTime.now())`).
- **Internal Comments**: Gated via `EntitlementEvaluationService.assertFeatureAccess(companyId, "recruiter.pipeline.internal_comments")`. Enforces `TEAM` vs `PRIVATE` read visibility where private comments are only visible to the author and company admins.
- **Follow-up Tasks**: Gated via `recruiter.pipeline.followup_tasks`. Supports complete lifecycle (`PENDING` -> `IN_PROGRESS` -> `COMPLETED`), auto-stamping completion timestamp and user.
- **Aggregated Application Timeline**: Gathers submission events, status transitions (`ApplicationStatusHistory`), recruiter & HM assignments, comments, tasks, and scheduled interviews (`InterviewRepository`), returning a chronologically ordered `List<ApplicationTimelineEventDto>`.
- **Safe Bulk Operations**: Gated via `recruiter.pipeline.bulk_operations` and bounded by `recruiter.pipeline.bulk_batch_limit`. Validates application IDs per tenant, executes batch updates, records `company.pipeline.bulk_operations_executed` usage, and returns comprehensive per-item status in `AtsBulkOperationResponse`.

### 3.4 Controller Layer: `RecruitmentPipelineController`
Exposes 16 dedicated REST endpoints under `/api/recruiter/pipeline`:
- `GET /api/recruiter/pipeline/applications/{applicationId}/collaboration-details`
- `POST /api/recruiter/pipeline/applications/{applicationId}/assign-hiring-manager`
- `POST /api/recruiter/pipeline/applications/{applicationId}/tags`
- `POST /api/recruiter/pipeline/applications/{applicationId}/next-action`
- `GET /api/recruiter/pipeline/applications/{applicationId}/comments`
- `POST /api/recruiter/pipeline/applications/{applicationId}/comments`
- `GET /api/recruiter/pipeline/applications/{applicationId}/tasks`
- `POST /api/recruiter/pipeline/applications/{applicationId}/tasks`
- `PUT /api/recruiter/pipeline/applications/{applicationId}/tasks/{taskId}`
- `GET /api/recruiter/pipeline/applications/{applicationId}/timeline`
- `POST /api/recruiter/pipeline/bulk-assign-collaborative`
- `POST /api/recruiter/pipeline/bulk-tags`
- `POST /api/recruiter/pipeline/bulk-create-task`

---

## 4. Frontend Architecture & Enterprise UX

Located in `src/main/resources/static/app/recruiter/pipeline/`:
- **`pipeline.html`**:
  - View Switcher: Interactive Kanban Board vs Table List View.
  - Advanced Filter Bar: Multi-attribute dropdowns for Hiring Manager, Candidate Tag search, Overdue SLA checkbox, and stage filters.
  - Floating Bulk Action Toolbar: Shows selected candidate count with 1-click Bulk Move, Bulk Assign, Bulk Tag, and Bulk Task triggers.
  - Candidate Collaboration Modal: Tabbed interface featuring Overview, Internal Notes & Comments, Follow-up Tasks, Chronological Timeline, and Ownership Assignments.
  - Bulk Action Modals: Modals with batch progress confirmation and failure reporting.
- **`pipeline.css`**:
  - Enterprise design system, high-contrast badges for overdue deadlines, task priority chips (`LOW`, `MED`, `HIGH`, `URGENT`), comment bubbles with author role badges, and sticky bulk toolbar.
- **`pipeline.js`**:
  - Responsive client-side controller managing Kanban drag-and-drop, board vs list rendering, live comments, task checklist management, tag editing, timeline rendering, and batch operations.
- **`pipeline.api.js`**:
  - Modular API client supporting all 16 collaboration and bulk operations with unified JWT authentication headers and robust error extraction.

---

## 5. Security & Multi-Tenancy Governance

1. **Strict Multi-Tenancy**: Every read and mutation asserts company ownership via `ApplicationRecruiterAuthorization.assertRecruiterAccess(userEmail)`. Cross-company application access is blocked with HTTP 403 / `AccessDeniedException`.
2. **Candidate Exclusion**: Collaboration comments and internal follow-up tasks are never returned to candidate-facing endpoints or profile APIs.
3. **Visibility Access Control**: Private notes (`CommentVisibility.PRIVATE`) are redacted for users other than the author unless the user is a `COMPANY_ADMIN` or `COMPANY_OWNER`.
4. **Subscription Protection**: Calls to premium features throw `SubscriptionEntitlementException` or `QuotaExceededException` when the company plan lacks capability or exceeds the batch quota.

---

## 6. Certification & Test Verification

### 6.1 Test Suite: `CandidateCollaborativePipelineAndSubscriptionTest.java`

17 comprehensive unit and integration tests were executed with 100% success rate:
- `assignHiringManager_success`: Verifies hiring manager linking and audit fields.
- `updateCandidateTags_success`: Verifies tag normalization and persistence.
- `updateNextAction_success`: Verifies next action tracking and overdue flag computation.
- `createComment_success`: Verifies comment authoring and role snapshotting.
- `createComment_throwsWhenSubscriptionFeatureDisabled`: Verifies entitlement gating on comments.
- `getComments_filtersPrivateCommentsForOtherUsers`: Verifies private comment visibility isolation.
- `getComments_showsPrivateCommentsToAuthor`: Verifies private comments visible to creator.
- `createFollowupTask_success`: Verifies task creation and priority assignment.
- `createFollowupTask_throwsWhenSubscriptionFeatureDisabled`: Verifies entitlement gating on tasks.
- `updateFollowupTask_completesTask`: Verifies completion timestamps and user attribution.
- `getTimeline_aggregatesAndSortsAllEvents`: Verifies complete chronological event synthesis across submissions, moves, assignments, comments, tasks, and interviews.
- `bulkAssign_success`: Verifies bulk recruiter & hiring manager assignment across applications.
- `bulkAssign_throwsWhenBulkOperationsDisabled`: Verifies subscription gating on bulk actions.
- `bulkAssign_throwsWhenExceedingBatchLimit`: Verifies plan quota enforcement on batch size.
- `bulkAddTags_success`: Verifies bulk appending of candidate tags.
- `bulkCreateTask_success`: Verifies bulk task delegation.
- `tenantIsolation_blocksCrossCompanyAccess`: Verifies cross-tenant data protection.

### 6.2 Regression & Backward Compatibility Verification

The regression test suite was executed combining Module 62 and canonical pipeline verification:
```
mvn test -Dtest=CandidateCollaborativePipelineAndSubscriptionTest,RecruitmentPipelineIntegrationTest
```
**Results:**
- Tests run: **38**
- Failures: **0**
- Errors: **0**
- Skipped: **0**
- Status: **BUILD SUCCESS**

Both the new collaborative pipeline features and all historical pipeline board, stage transition, recruiter assignment, and evaluation services passed without regression.

