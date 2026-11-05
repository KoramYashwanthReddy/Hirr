# MODULE 13 — HIRING MANAGER REQUISITIONS, APPROVAL & JOB PUBLISHING WORKFLOW AUDIT & ARCHITECTURE SPECIFICATION

## 1. Executive Summary

Module 13 establishes the **Hiring Manager Requisition, Approval, and Job Publishing Workflow** within HirrApp. Prior to this module, the Hiring Manager interface and backend suffered from fundamental architectural, functional, and security deficits:
1. **Total Absence of Requisition Domain**: HirrApp possessed no requisition entity, data model, or workflow engine. Requisition creation, business justification, multi-level approval, return-for-changes, and conversion to canonical job postings were completely unimplemented.
2. **Global Cross-Tenant Data Leaks in Existing Endpoints**:
   - `HiringManagerController.getDashboard()` executed global un-scoped queries (`jobPostingRepository.countByStatus("ACTIVE")` and `jobApplicationRepository.count()`), exposing all tenant metrics platform-wide.
   - `HiringManagerController.getOpenPositions()` invoked `jobPostingRepository.searchJobs(null, "ACTIVE", ...)` without company ID or hiring manager filtering, displaying competitor and external companies' job requisitions.
   - `HiringManagerController.getApplications()` queried `jobApplicationRepository.findAll(pageable)`, exposing sensitive candidate personal information across all tenants without verifying company membership.
3. **Hardcoded Frontend**:
   - `/app/hiring-manager/jobs/index.html` contained static dummy HTML rows (`REQ-2026-081`, `24 Candidates`, `Active Hiring`) with zero dynamic JavaScript integration.
   - No interactive requisition submission, editing, review, or approval forms existed.
4. **Lack of Separation of Duties**:
   - No guardrails prevented hiring managers from self-authorizing their own requisitions, violating standard enterprise recruitment compliance.

This module resolves these gaps by introducing a first-class `JobRequisition` domain, strict multi-tenant company isolation, a formal 7-state finite state machine, enforced separation of duties (requesters cannot approve their own requisitions without company owner/admin authority), integration with the canonical `JobPosting` entity, and a fully interactive Hiring Manager workspace.

---

## 2. Existing Components Inspected & Reuse Strategy

| Component | Current State | Reusability & Architecture Strategy |
| :--- | :--- | :--- |
| `JobPosting` & `job_postings` | Authoritative canonical job entity (Modules 02, 07, 10–12). | **Strict Reuse**: Must remain the single source of truth for published jobs. Requisitions will reference `jobPostingId`. |
| `HiringManagerController` | Contains un-scoped `/dashboard`, `/positions`, `/applications`, `/applications/{id}/decision`. | **Refactor & Secure**: Add company and hiring-manager scoping to existing endpoints; add all `/requisitions` endpoints. |
| `CompanyMember` & `CompanyRole` | Supports `HIRING_MANAGER`, `RECRUITER`, `COMPANY_ADMIN`, `COMPANY_OWNER`. | **Strict Reuse**: Resolve tenant authorization and role eligibility through `companyMemberRepository`. |
| `CompanyAccessPolicyService` | Enforces active company membership and verified recruitment access. | **Strict Reuse**: Integrate into every requisition mutation to enforce company status and recruitment capabilities. |
| `JobManagementService` | Canonical service for creating, updating, pausing, resuming, and closing jobs. | **Strict Reuse**: Converting an approved requisition invokes `JobManagementService.createJob(...)`. |
| `CacheInvalidationService` | Redis cache invalidation for company jobs and dashboard metrics. | **Strict Reuse**: Invalidate company requisition and job caches on every requisition lifecycle event. |
| `schema.sql` | Authoritative PostgreSQL DDL initialization schema. | **Extend**: Add `job_requisitions` and `job_requisition_audits` tables with appropriate indexes and foreign keys. |
| Frontend `/app/hiring-manager/` | Static HTML templates and partially wired scripts. | **Modernize**: Replace static table in `jobs/index.html` with real dynamic UI, KPI cards, tabs, and modals. |

---

## 3. Requisition Domain & Data Model Design

The requisition entity represents an internal hiring request before it becomes a public job posting.

### A. Entity: `JobRequisition` (`job_requisitions` table)
- `id`: BIGSERIAL PRIMARY KEY
- `requisition_number`: VARCHAR(50) NOT NULL UNIQUE (e.g. `REQ-2026-0001`)
- `company_id`: BIGINT NOT NULL (Indexed, FK to `companies`)
- `company_name`: VARCHAR(255)
- `department`: VARCHAR(100)
- `hiring_manager_id`: BIGINT NOT NULL (Indexed, FK to `users`)
- `hiring_manager_name`: VARCHAR(100)
- `hiring_manager_email`: VARCHAR(100)
- `title`: VARCHAR(255) NOT NULL
- `justification`: TEXT (Business hiring justification)
- `employment_type`: VARCHAR(50) (Full-time, Part-time, Contract, Internship)
- `work_arrangement`: VARCHAR(50) (Remote, Hybrid, On-site)
- `location`: VARCHAR(255)
- `openings_count`: INT NOT NULL DEFAULT 1
- `experience_level`: VARCHAR(50) (Entry, Mid, Senior, Lead, Executive)
- `salary_range`: VARCHAR(100)
- `required_skills`: TEXT
- `preferred_qualifications`: TEXT
- `target_hiring_date`: DATE
- `priority`: VARCHAR(30) NOT NULL DEFAULT 'MEDIUM' (LOW, MEDIUM, HIGH, URGENT)
- `status`: VARCHAR(50) NOT NULL DEFAULT 'DRAFT' (DRAFT, SUBMITTED, UNDER_REVIEW, CHANGES_REQUESTED, APPROVED, REJECTED, CANCELLED)
- `approval_policy`: VARCHAR(50) DEFAULT 'STANDARD'
- `job_posting_id`: BIGINT (Indexed, FK to `job_postings`, nullable)
- `assigned_recruiter_id`: BIGINT
- `assigned_recruiter_name`: VARCHAR(255)
- `reviewer_id`: BIGINT
- `reviewer_name`: VARCHAR(255)
- `reviewer_notes`: TEXT
- `changes_feedback`: TEXT
- `submitted_at`: TIMESTAMP
- `decision_at`: TIMESTAMP
- `created_at`: TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
- `updated_at`: TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
- `version`: BIGINT NOT NULL DEFAULT 0 (Optimistic locking)

### B. Entity: `JobRequisitionAudit` (`job_requisition_audits` table)
- `id`: BIGSERIAL PRIMARY KEY
- `requisition_id`: BIGINT NOT NULL (Indexed, FK to `job_requisitions`)
- `requisition_number`: VARCHAR(50)
- `company_id`: BIGINT NOT NULL
- `action`: VARCHAR(50) NOT NULL (CREATED, UPDATED, SUBMITTED, REVIEW_STARTED, CHANGES_REQUESTED, RESUBMITTED, APPROVED, REJECTED, CANCELLED, JOB_CONVERTED, JOB_PUBLISHED)
- `previous_status`: VARCHAR(50)
- `new_status`: VARCHAR(50)
- `actor_id`: BIGINT
- `actor_name`: VARCHAR(100)
- `actor_email`: VARCHAR(100)
- `actor_role`: VARCHAR(50)
- `notes`: TEXT
- `timestamp`: TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP

---

## 4. Requisition State Machine & Transition Matrix

```
       ┌───────────┐
       │   DRAFT   │◄─────────────────────────────┐
       └─────┬─────┘                              │
             │ Submit                             │
             ▼                                    │
       ┌───────────┐                              │
       │ SUBMITTED │◄───────────────┐             │
       └─────┬─────┘                │             │
             │ Begin Review         │             │
             ▼                      │             │
       ┌──────────────┐             │ Resubmit    │
       │ UNDER_REVIEW │             │             │
       └──┬────┬────┬─┘             │             │
          │    │    └─ Request ──►┌─┴───────────────┐
          │    │       Changes    │CHANGES_REQUESTED│
          │    │                  └────────┬────────┘
          │    ▼ Approve                   │ Cancel
          │  ┌──────────┐                  │
          │  │ APPROVED │                  │
          │  └────┬─────┘                  │
          │       │ Convert to Job         ▼
          │       ▼                  ┌───────────┐
          │  ┌──────────┐            │ CANCELLED │
          │  │JOB POSTED│            └───────────┘
          │  └──────────┘                  ▲
          ▼ Reject                         │
     ┌──────────┐                          │
     │ REJECTED │                          │
     └──────────┘                          │
          ▲                                │
          └─────────── Cancel ─────────────┘
```

| Current State | Permitted Action | Next State | Authorized Actors | Required Inputs |
| :--- | :--- | :--- | :--- | :--- |
| `DRAFT` | Submit | `SUBMITTED` | Requisition Owner / Hiring Manager | Mandatory title, department, justification |
| `DRAFT` | Cancel | `CANCELLED` | Requisition Owner / Hiring Manager | Optional cancellation reason |
| `SUBMITTED` | Start Review | `UNDER_REVIEW` | Company Approver (Admin / Owner) | None |
| `UNDER_REVIEW` | Request Changes | `CHANGES_REQUESTED` | Company Approver (Admin / Owner) | Actionable feedback string |
| `CHANGES_REQUESTED`| Resubmit | `SUBMITTED` | Requisition Owner / Hiring Manager | Updated fields |
| `CHANGES_REQUESTED`| Cancel | `CANCELLED` | Requisition Owner / Hiring Manager | Optional cancellation reason |
| `UNDER_REVIEW` | Approve | `APPROVED` | Company Approver (Admin / Owner) | Reviewer notes |
| `UNDER_REVIEW` | Reject | `REJECTED` | Company Approver (Admin / Owner) | Mandatory rejection reason |
| `APPROVED` | Convert to Job | `APPROVED` (Job Linked)| Hiring Manager / Admin / Recruiter | Optional publish flag |

---

## 5. Separation of Duties & Authorization Policy

1. **Self-Approval Restriction**: A Hiring Manager who created a requisition CANNOT approve their own requisition when acting purely in the `HIRING_MANAGER` role. The approval API verifies the actor's company membership role; callers lacking `COMPANY_OWNER`, `COMPANY_ADMIN`, `ADMIN`, or `SUPER_ADMIN` are rejected with `AccessDeniedException`.
2. **Company Scoping**: Every requisition action strictly resolves `companyId` from the authenticated user's active membership via `resolveUserCompanyId(...)`. Access to foreign company requisitions is immediately blocked with `UnauthorizedException`.
3. **Tenant Privacy**: Candidate details and evaluation notes remain protected; only aggregate counts are displayed on requisition overviews.

---

## 6. Implementation Action Plan & Execution Log

1. **Database Schema**: Added `job_requisitions` and `job_requisition_audits` to `schema.sql` with statement separators (`^^^`) and appropriate indexing.
2. **Domain Entities & Repositories**:
   - `JobRequisition`, `JobRequisitionAudit` in package `com.hyrrapp.modules.hiringmanager.entity`.
   - `JobRequisitionRepository`, `JobRequisitionAuditRepository` in package `com.hyrrapp.modules.hiringmanager.repository`.
3. **DTOs & Mappers**:
   - `RequisitionCreateRequest`, `RequisitionUpdateRequest`, `RequisitionDecisionRequest`, `RequisitionResponse`, `RequisitionDashboardDto`, `RequisitionAuditDto`, and `RequisitionDtoMapper` in package `com.hyrrapp.modules.hiringmanager.dto`.
4. **Service Layer**:
   - `JobRequisitionService` & `JobRequisitionServiceImpl` in package `com.hyrrapp.modules.hiringmanager.service`.
5. **Controller Layer**:
   - Updated `HiringManagerController` with company isolation scoping and 13 comprehensive requisition endpoints.
6. **Frontend Implementation**:
   - Modernized `/app/hiring-manager/jobs/index.html`, `/app/hiring-manager/jobs/jobs.css`, `/app/hiring-manager/jobs/jobs.js`, and expanded `/app/hiring-manager/api.js`.
7. **Automated Test Suites**:
   - Backend Integration: `HiringManagerRequisitionWorkspaceIntegrationTest.java` (19 passing tests).
   - Controller Layer: `HiringManagerControllerTest.java` (5 passing tests).
   - Frontend Suite: `hiring-manager-requisition-workspace.test.mjs` (15 passing tests).
   - Database Guardrails: `DatabaseMigrationGovernanceTest` and `DatabaseOwnershipGuardrailTest` (20 passing tests).
   - Cross-Workspace Regression: 67 total tests passed across Recruiter, Company Admin, Company Owner, and Hiring Manager workspaces.

---

## 7. Automated Test Verification Results

| Test Suite | Command | Total Tests | Passed | Failures / Errors |
|:---|:---|:---:|:---:|:---:|
| **Frontend Workspace Engine** | `node --test src/test/javascript/hiring-manager-requisition-workspace.test.mjs` | 15 | 15 | 0 |
| **Backend Integration Suite** | `mvnw.cmd test -Dtest=HiringManagerRequisitionWorkspaceIntegrationTest` | 19 | 19 | 0 |
| **Controller Security Suite** | `mvnw.cmd test -Dtest=HiringManagerControllerTest` | 5 | 5 | 0 |
| **Database Migration & Ownership** | `mvnw.cmd test -Dtest=DatabaseMigrationGovernanceTest,DatabaseOwnershipGuardrailTest` | 20 | 20 | 0 |
| **Full Jobs Workspace Regression** | `mvnw.cmd test -Dtest=HiringManagerRequisitionWorkspaceIntegrationTest,HiringManagerControllerTest,RecruiterJobWorkspaceIntegrationTest,CompanyAdminJobWorkspaceIntegrationTest,CompanyOwnerJobWorkspaceIntegrationTest` | 67 | 67 | 0 |

---

## 8. Acceptance Checklist

- [x] **Requisition Domain & Entity Model**: `JobRequisition` and `JobRequisitionAudit` entities defined with appropriate constraints and indices.
- [x] **Lifecycle State Machine**: All 7 states (`DRAFT`, `SUBMITTED`, `UNDER_REVIEW`, `CHANGES_REQUESTED`, `APPROVED`, `REJECTED`, `CANCELLED`) enforced with validation against invalid state transitions.
- [x] **Separation of Duties & Approval Controls**: Hiring Managers cannot self-approve requisitions. Approvals/rejections strictly require `COMPANY_OWNER` or `COMPANY_ADMIN` authority and throw `AccessDeniedException` when violated.
- [x] **Canonical Job Conversion**: Approved requisitions seamlessly convert into canonical `JobPosting` entities via `JobManagementService.createJob(...)`, setting `publishedJobId` and timestamping publication.
- [x] **Multi-Tenant Isolation**: Strict `companyId` validation and membership checks across all requisition and hiring manager endpoints. Cross-tenant queries are blocked with `UnauthorizedException`.
- [x] **Frontend Modernization**: Replaced placeholder mock page with high-performance responsive workspace featuring 6 KPI summary cards, tab count badges, instant search debouncing, priority filters, Create Requisition modal, Decision modal, Audit Timeline modal, and CSV export.
- [x] **Database Guardrail Compliance**: Schema changes cleanly integrated into `schema.sql` with zero extraneous manual migration files beyond `V79_1`.
- [x] **Automated Test Coverage**: 100% green build across unit, integration, controller, and frontend test suites with zero regressions.

