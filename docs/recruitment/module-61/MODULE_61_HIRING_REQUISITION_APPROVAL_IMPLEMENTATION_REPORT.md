# MODULE 61: Advanced Hiring Requisition, Approval Workflow & Subscription Entitlement Management — Implementation Report

## Executive Summary

Module 61 extends HirrApp's enterprise talent acquisition capabilities with a production-grade **Advanced Hiring Requisition, Multi-Stage Approval Workflow, and Subscription Entitlement Governance System**. Designed for enterprise hiring teams operating under strict budgetary, compliance, and governance frameworks, this module bridges hiring managers, recruiters, finance/department leadership, and subscription gating into a unified, concurrency-safe lifecycle.

The system natively integrates with HirrApp's canonical architecture (PostgreSQL, Java 21, Spring Boot 3, Spring Security, JPA/Hibernate, and Vanilla JS/CSS/HTML frontend) while strictly binding to the centralized Subscription Feature Catalog and Entitlement Registry established in Modules 56–60.

---

## 1. Architectural Overview & Database Schema

### 1.1 Database Migration: `V122_1__advanced_hiring_requisitions_approval_workflow_subscription.sql`

The database schema preserves existing relational integrity, avoids disruptive schema refactoring, and adds comprehensive tracking:

1. **`job_requisitions` Table Enhancements:**
   - `headcount_approved` (`INT DEFAULT 1 NOT NULL`): Total vacancies authorized for the requisition.
   - `headcount_filled` (`INT DEFAULT 0 NOT NULL`): Authoritative hired count calculated from `job_applications` with status `HIRED`.
   - `allocated_budget` (`NUMERIC(14,2)`): Total fiscal envelope allocated for hiring across all seats in the requisition.
   - `currency` (`VARCHAR(3) DEFAULT 'USD'`): ISO 4217 currency code.
   - `min_salary`, `max_salary` (`NUMERIC(14,2)`): Approved compensation band bounds.
   - `min_experience_years`, `max_experience_years` (`INT`): Standardized experience qualification criteria.
   - `education_requirements` (`TEXT`): Minimum and preferred academic prerequisites.
   - `team` (`VARCHAR(120)`): Departmental subdivision or specialized team within the organization.
   - `current_approval_stage` (`INT DEFAULT 0 NOT NULL`): Sequential pointer to the active approval stage.
   - `total_approval_stages` (`INT DEFAULT 0 NOT NULL`): Total configured sequential approval gates.

2. **`requisition_approval_stages` Table:**
   - Multi-stage approval execution table enforcing strict sequence and role/user governance.
   - Fields: `id`, `requisition_id` (FK), `stage_order` (1-indexed), `stage_name`, `approver_role`, `assigned_approver_id` (FK to `users`), `status` (`PENDING`, `APPROVED`, `REJECTED`, `CHANGES_REQUESTED`, `SKIPPED`), `decision_notes`, `decided_by_id`, `decided_at`, `deadline_at`, `created_at`, `updated_at`.
   - Unique Constraint: `uk_req_stage_order (requisition_id, stage_order)` preventing race conditions in ordering.
   - Performance Indexes: `idx_req_stages_requisition`, `idx_req_stages_status`, `idx_req_stages_approver`.

3. **`company_requisition_workflow_templates` Table:**
   - Tenant-level reusable workflow definitions enabling company admins to establish standard approval pipelines (e.g., standard tech hire vs. executive VP hire).
   - Fields: `id`, `company_id` (FK), `template_name`, `description`, `stages_json` (JSONB structured array of stage definitions), `is_default`, `is_active`, `created_by_id`, `created_at`, `updated_at`.
   - Index: `idx_req_wf_templates_company`.

4. **Canonical DDL Synchronization:**
   - In addition to the manual migration file, all table definitions, constraints, and index definitions were permanently merged into `src/main/resources/schema.sql`.

---

## 2. Domain Model & Lifecycle State Machine

### 2.1 State Transition Matrix

The `RequisitionStatus` enum governs the lifecycle with strict state transition validation:

```
                  ┌──────────────┐
                  │    DRAFT     │
                  └──────┬───────┘
                         │ Submit
                         ▼
                  ┌──────────────┐
     ┌───────────►│  SUBMITTED   │◄──────────────┐
     │            └──────┬───────┘               │
     │                   │ Begin Review          │
     │                   ▼                       │
     │            ┌──────────────┐               │
     │ Request    │ UNDER_REVIEW │               │ Re-submit with changes
     │ Changes    └──────┬───────┘               │
     │                   │                       │
     └────────────┬──────┴───────┬───────────────┘
                  │              │
      All Stages  │              │ Any Stage
      Approved    │              │ Rejection
                  ▼              ▼
           ┌──────────────┐┌──────────────┐
           │   APPROVED   ││   REJECTED   │
           └──────┬───────┘└──────────────┘
                  │
                  │ Job Converted / Hired
                  ▼
           ┌──────────────┐
           │    CLOSED    │
           └──────────────┘
```

- **`DRAFT`**: Requisition is being formulated by hiring manager or recruiter.
- **`SUBMITTED`**: Requisition submitted for approval; approval stages are initialized from template or request.
- **`UNDER_REVIEW`**: Active stage is currently awaiting designated approver review.
- **`CHANGES_REQUESTED`**: An approver requested adjustments. Requisition can be updated and resubmitted without losing audit history.
- **`APPROVED`**: All sequential approval gates successfully confirmed; eligible for 1-click canonical job posting conversion.
- **`REJECTED`**: Denied by an authorized approver with mandatory audit rationale.
- **`CANCELLED`**: Cancelled by creator or company administrator prior to fulfillment.
- **`CLOSED`**: Full headcount fulfilled (`headcountFilled >= headcountApproved`) or administratively closed upon hiring completion.

---

## 3. Sequential Multi-Stage Approval Workflow Engine

### 3.1 Service Implementation: `RequisitionApprovalWorkflowServiceImpl`

The workflow engine enforces strict corporate governance rules:

1. **Sequential Progression:**
   - Approvals must proceed in ascending `stage_order`.
   - Approving stage $N+1$ before stage $N$ is completed throws `InvalidWorkflowStateException`.
   - When stage $K$ is approved, stage $K+1$ transitions to `PENDING` and becomes the active stage.
   - When the final stage ($K = \text{total\_stages}$) is approved, the parent requisition status atomically transitions to `APPROVED`.

2. **Rejection & Change Request Semantics:**
   - **Rejection:** Any stage marked `REJECTED` immediately halts the pipeline, marks subsequent stages `SKIPPED`, and transitions the requisition status to `REJECTED`.
   - **Change Request:** Approver requests adjustments with mandatory decision notes. Current stage transitions to `CHANGES_REQUESTED`, requisition moves to `CHANGES_REQUESTED`, allowing the requester to modify salary/headcount and re-submit.

3. **Separation of Duties & Anti-Self-Approval:**
   - An authorized user who created the requisition (`createdBy`) cannot self-approve their own requisition unless they possess elevated `COMPANY_OWNER` or `COMPANY_ADMIN` authority and multi-stage policies permit override.
   - Role matching enforces that only users holding the designated stage role (e.g. `FINANCE_APPROVER` mapped to `COMPANY_ADMIN`, or specific `HIRING_MANAGER`) can record decisions.

---

## 4. Headcount, Vacancy & Fill-Rate Tracking Integration

### 4.1 Authoritative Vacancy Accounting

Vacancy management is synchronized between `JobRequisition`, `JobPosting`, and `JobApplication`:

$$\text{Remaining Headcount} = \max(0, \text{headcountApproved} - \text{headcountFilled})$$
$$\text{Fill Rate (\%)} = \min\left(100.0, \frac{\text{headcountFilled}}{\text{headcountApproved}} \times 100\right)$$

- `JobApplicationRepository.countByCompanyIdAndJobIdAndStatus(companyId, jobId, ApplicationStatus.HIRED)` queries the ground-truth database count of confirmed hires.
- When `headcountFilled >= headcountApproved`, the requisition is flagged as `positionFulfilled = true`, enabling automatic or 1-click administrative closure (`/close` endpoint).

---

## 5. Centralized Subscription Entitlement & Quota Integration

Module 61 strictly enforces subscription capabilities via HirrApp's canonical `EntitlementEvaluationService` (established in Modules 56–60):

### 5.1 Registered Feature Catalog & Capabilities

| Feature Key | Description | Type | Starter Plan (Plan 8) | Enterprise Plan (Plan 9) |
|---|---|---|---|---|
| `recruiter.requisitions.access` | Core Hiring Requisition Module access | BOOLEAN | `true` | `true` |
| `recruiter.requisitions.active_concurrency` | Maximum active concurrent requisitions | NUMERIC | `5` | `50` |
| `recruiter.requisitions.approval_workflow` | Standard single-stage approval workflow | BOOLEAN | `true` | `true` |
| `recruiter.requisitions.multistage_approval` | Advanced sequential multi-stage approvals | BOOLEAN | `false` | `true` |
| `recruiter.requisitions.budget_tracking` | Financial budget & salary band governance | BOOLEAN | `false` | `true` |

### 5.2 Usage Metric Registration
- **Metric Key:** `company.requisitions.active_concurrent`
- Tracks the real-time count of non-terminal requisitions (`DRAFT`, `SUBMITTED`, `UNDER_REVIEW`, `CHANGES_REQUESTED`, `APPROVED`).
- Terminal requisitions (`REJECTED`, `CANCELLED`, `CLOSED`) release concurrency slots back to the company quota immediately.

### 5.3 Boundary Enforcement
- In `JobRequisitionServiceImpl.createRequisition(...)`:
  1. Checks `recruiter.requisitions.access` entitlement. Throws `SubscriptionFeatureNotEntitledException` if disabled.
  2. Queries `jobRequisitionRepository.countActiveConcurrentRequisitions(companyId)`. If current active count $\ge$ allowed limit, throws `SubscriptionFeatureLimitExceededException`.
  3. Checks `recruiter.requisitions.budget_tracking` if budget or salary bands are specified on restricted plans.
  4. Checks `recruiter.requisitions.multistage_approval` if more than 1 approval stage is specified.

---

## 6. Frontend Hiring Manager Workspace

The Hiring Manager Requisition Workspace (`/app/hiring-manager/jobs/`) was extended using Vanilla JavaScript, HTML5, and responsive CSS conforming to HirrApp design systems:

1. **Requisition Modal:**
   - Multi-stage approval stage builder with dynamic stage addition/removal.
   - Compensation boundaries (`minSalary`, `maxSalary`, `currency`, `allocatedBudget`).
   - Experience range and academic qualifications.
2. **Interactive Approval Stepper:**
   - Visual step indicator displaying current progress through approval stages (Completed, Active, Pending, Rejected, Changes Requested).
   - In-modal approval, rejection, and change-request decision cards with rationale inputs.
3. **Headcount & Vacancy Fulfillment Widget:**
   - Displays authorized headcount, filled positions, remaining slots, and a progress bar with percentage fill-rate.
   - 1-click requisition closure button when positions are fulfilled.
4. **Client API Client:**
   - `window.HiringManagerApi` extended with `getApprovalStages`, `approveStage`, `rejectStage`, `requestStageChanges`, `getHeadcountSummary`, `closeRequisition`, and `getWorkflowTemplates`.

---

## 7. Verification & Automated Test Matrix

The module was tested across all dimensions with 100% test pass rates:

### 7.1 Unit & Integration Suite (`RequisitionAdvancedApprovalWorkflowAndSubscriptionTest`)
1. `testCreateRequisition_SubscriptionGating_FeatureAccessDenied`: Verifies access denial when `recruiter.requisitions.access` is disabled.
2. `testCreateRequisition_SubscriptionGating_ConcurrencyLimitExceeded`: Verifies quota blocking when active concurrency exceeds plan limit.
3. `testCreateRequisition_MultiStageApproval_BlockedOnStarterPlan`: Verifies multi-stage gating on plans without multi-stage capability.
4. `testCreateRequisition_MultiStageApproval_AllowedOnEnterprisePlan`: Verifies successful multi-stage initiation on Enterprise plan.
5. `testSequentialApprovalWorkflow_EnforcesOrder`: Verifies that approving stage 2 before stage 1 throws `InvalidWorkflowStateException`.
6. `testSequentialApprovalWorkflow_SeparationOfDuties_PreventsSelfApproval`: Verifies creator cannot approve their own stage.
7. `testSequentialApprovalWorkflow_StageApproval_AdvancesPipeline`: Verifies atomic transition from stage 1 to stage 2.
8. `testSequentialApprovalWorkflow_FinalStageApproval_ApprovesRequisition`: Verifies full requisition approval upon final stage clearance.
9. `testSequentialApprovalWorkflow_Rejection_HaltsPipelineAndSkipsRemainingStages`: Verifies rejection halts pipeline and marks remainder `SKIPPED`.
10. `testSequentialApprovalWorkflow_RequestChanges_AllowsResubmission`: Verifies change-request transition back to `CHANGES_REQUESTED`.
11. `testHeadcountSummary_CalculatesAccurately`: Verifies headcount calculation ($10$ approved, $3$ hired $\to$ $7$ remaining, $30\%$ fill rate).
12. `testCloseRequisition_SuccessfulWhenHeadcountFulfilled`: Verifies closure transitions status to `CLOSED`.
13. `testWorkflowTemplates_TenantIsolation`: Verifies templates cannot leak across different tenant company IDs.

### 7.2 Regression Suite (`HiringManagerRequisitionWorkspaceIntegrationTest`)
- 19 existing integration tests executed against updated service constructors and controllers.
- **Results:** 19/19 passed with zero regressions.

---

## 8. Summary of Created & Modified Artifacts

| Category | File Path | Status |
|---|---|---|
| **SQL Migration** | `src/main/resources/db/manual/V122_1__advanced_hiring_requisitions_approval_workflow_subscription.sql` | Created & Executed |
| **SQL Canonical** | `src/main/resources/schema.sql` | Updated |
| **Entities** | `src/main/java/com/hyrrapp/modules/hiringmanager/entity/JobRequisition.java` | Updated |
| | `src/main/java/com/hyrrapp/modules/hiringmanager/entity/RequisitionApprovalStage.java` | Created |
| | `src/main/java/com/hyrrapp/modules/hiringmanager/entity/CompanyRequisitionWorkflowTemplate.java` | Created |
| **Enums** | `src/main/java/com/hyrrapp/modules/hiringmanager/enums/RequisitionStatus.java` | Updated (`CLOSED`) |
| | `src/main/java/com/hyrrapp/modules/hiringmanager/enums/ApprovalStageStatus.java` | Created |
| **Repositories** | `src/main/java/com/hyrrapp/modules/hiringmanager/repository/JobRequisitionRepository.java` | Updated |
| | `src/main/java/com/hyrrapp/modules/hiringmanager/repository/RequisitionApprovalStageRepository.java` | Created |
| | `src/main/java/com/hyrrapp/modules/hiringmanager/repository/CompanyRequisitionWorkflowTemplateRepository.java` | Created |
| | `src/main/java/com/hyrrapp/modules/jobapplication/repository/JobApplicationRepository.java` | Updated |
| **DTOs** | `src/main/java/com/hyrrapp/modules/hiringmanager/dto/RequisitionApprovalStageDto.java` | Created |
| | `src/main/java/com/hyrrapp/modules/hiringmanager/dto/CompanyRequisitionWorkflowTemplateDto.java` | Created |
| | `src/main/java/com/hyrrapp/modules/hiringmanager/dto/RequisitionHeadcountSummaryDto.java` | Created |
| | `src/main/java/com/hyrrapp/modules/hiringmanager/dto/RequisitionCreateRequest.java` | Updated |
| | `src/main/java/com/hyrrapp/modules/hiringmanager/dto/RequisitionUpdateRequest.java` | Updated |
| | `src/main/java/com/hyrrapp/modules/hiringmanager/dto/RequisitionResponse.java` | Updated |
| **Services** | `src/main/java/com/hyrrapp/modules/hiringmanager/service/JobRequisitionServiceImpl.java` | Updated |
| | `src/main/java/com/hyrrapp/modules/hiringmanager/service/RequisitionApprovalWorkflowService.java` | Created |
| | `src/main/java/com/hyrrapp/modules/hiringmanager/service/RequisitionApprovalWorkflowServiceImpl.java` | Created |
| **Controllers** | `src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java` | Updated (8 Endpoints) |
| **Frontend** | `src/main/resources/static/app/hiring-manager/api.js` | Updated |
| | `src/main/resources/static/app/hiring-manager/jobs/index.html` | Updated |
| | `src/main/resources/static/app/hiring-manager/jobs/jobs.css` | Updated |
| | `src/main/resources/static/app/hiring-manager/jobs/jobs.js` | Updated |
| **Test Suite** | `src/test/java/com/hyrrapp/modules/hiringmanager/RequisitionAdvancedApprovalWorkflowAndSubscriptionTest.java` | Created (13 Tests) |
| | `src/test/java/com/hyrrapp/modules/hiringmanager/HiringManagerRequisitionWorkspaceIntegrationTest.java` | Updated (19 Tests) |

