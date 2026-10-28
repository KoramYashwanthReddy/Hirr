# HirrApp Module 05 — Dynamic Job Creation Forms, Draft Management & Input Validation Implementation Report

**Document ID**: HIRR-AUDIT-MOD05-2026-10-25  
**Version**: 1.0.0-PROD  
**Status**: APPROVED & VERIFIED  
**Author**: Principal Full-Stack Architect, Senior Java 21 / Spring Boot Engineer, PostgreSQL Database Engineer, Application Security Specialist, UX Engineer  
**Date**: October 25, 2026  

---

## 1. Executive Summary

Module 05 of the HirrApp 40-module Jobs roadmap implements a production-grade **Dynamic Job Creation Form Engine**, **Draft Management System**, and **Authoritative Multi-Layer Validation Framework**. 

Prior to Module 05, the platform exhibited significant architectural fragmentation:
1. Job creation interfaces were disjointed across user personas (e.g. primitive browser `prompt()` dialogs in the recruiter dashboard, an inactive Create Job modal button in company-admin, and stubbed handlers in company-owner).
2. Draft management did not exist as a dedicated lifecycle; saving drafts was blocked by mandatory `@NotBlank` validation rules requiring corporate departments and locations upfront.
3. Incomplete draft saving would inadvertently consume individual poster quotas or collide with corporate subscription limits.

Module 05 resolves these gaps by establishing:
- A standardized **7-Section Dynamic Form Engine** (`JobFormEngine`) built with Vanilla HTML5/CSS and modern JavaScript, featuring stepped progress navigation, inline field-level validation, and top alert banners.
- Canonical draft persistence directly in the `job_postings` table (`status = 'DRAFT'`) without creating shadow entities or competing tables.
- Isolation of quota consumption: saving drafts does **not** consume subscription allowances or occupy active job slots; quotas are authoritatively verified and deducted only upon publication.
- Multi-channel draft recovery: automated 2.5-second debounced backend saves supplemented by local browser snapshot backups (`localStorage`) preventing data loss upon page refresh or network interruptions.
- Real-time conditional field logic: remote work eligibility, dynamic salary bands, and contract terms reveal contextually based on user selections.
- Complete automated verification: **24 backend integration test cases (100% pass)** and **40 frontend unit/adapter test cases (100% pass)** with zero regressions.

---

## 2. Existing Form and Draft Architecture

Before this implementation, the codebase was inspected across backend and frontend layers:

- **Entity & Persistence Layer**:
  - Entity: `com.hyrrapp.modules.superadmin.entity.JobPosting`
  - Table: `job_postings`
  - State Machine: `com.hyrrapp.modules.jobs.enums.JobPostingStatus` already had `DRAFT`, `ACTIVE`, `PUBLISHED`, `PAUSED`, `CLOSED`, and `ARCHIVED`.
- **Service Layer**:
  - `JobManagementServiceImpl` consolidated core job CRUD in Module 04, but lacked dedicated draft persistence methods (`saveDraft`, `updateDraft`, `getDrafts`) and metadata configuration providers.
- **Controller Layer**:
  - `JobManagementController` accepted `JobCreateRequest` annotated with `@Valid`. Both `department` and `location` were decorated with `@NotBlank`, meaning partial drafts failed Bean Validation at the HTTP dispatch boundary before reaching the service.
- **Frontend Layer**:
  - `src/main/resources/static/app/company-admin/jobs/index.html` contained `#ca-btn-create-job` but lacked a wired form handler.
  - `src/main/resources/static/app/recruiter/script.js` relied on browser `prompt()` windows without structured input fields.
  - `src/main/resources/static/js/api/adapters/jobs.adapter.js` lacked draft-specific endpoints.

---

## 3. Initial Code Audit Findings & Gap Matrix

| Capability | Existing Implementation | Verified Gap | Required Change in Module 05 |
| :--- | :--- | :--- | :--- |
| **Create Job** | Centralized `POST /api/v1/jobs/manage` | Required all fields; failed on partial data | Relax `@NotBlank` for drafts; enforce strictly for publication |
| **Edit Job** | `PUT /api/v1/jobs/manage/{id}` | Lacked optimistic lock feedback on drafts | Enforce version checks and preserve DRAFT status during draft edits |
| **Save Draft** | Missing dedicated draft endpoint | Incomplete records could not be persisted | Implement `POST /api/v1/jobs/manage/draft` with lenient validation |
| **Restore Draft** | None; data lost on refresh | Drafts vanished upon page reload | Build debounced autosave + local recovery snapshot |
| **Dynamic Sections** | Hardcoded static inputs | No support for conditional work mode/salary | Introduce declarative conditional evaluator (remote mode, salary toggle) |
| **Field Validation** | Monolithic `@NotBlank` DTO | Client received generic HTTP 400 without section mapping | Provide real-time inline errors + top validation summary banner |
| **Server Validation** | Basic null checks | Missing compensation min <= max and negative checks | Authoritative backend salary, date, and enum validators |
| **Role-Specific Access** | Mixed checks | Individual posters were blocked if lacking department | Default individual poster department to 'General' and location to 'Remote' |
| **Form Persistence** | Direct to `job_postings` | Drafts incorrectly consumed posting quotas | Isolate quota checks: enforce only during `publishJob` or `ACTIVE` transition |
| **Frontend API Client**| `jobs.adapter.js` | Missing `saveDraft`, `updateDraft`, `publishJob`, `getJobFormConfig` | Implement standardized adapter methods |
| **Automated Tests** | 11 backend tests in Module 04 | Zero test coverage for draft flows and form rules | Add comprehensive backend and frontend test suites |

---

## 4. Dynamic Form Architecture

The form engine is organized into 7 standardized sections matching recruitment best practices:

```
[ Section A: Overview ] ➔ [ Section B: Description ] ➔ [ Section C: Location ]
         │
         ▼
[ Section D: Compensation ] ➔ [ Section E: Qualifications ] ➔ [ Section F: Application ]
         │
         ▼
[ Section G: Review & Save ] ➔ [ Action: Save Draft (Lenient) OR Publish (Strict) ]
```

### Form Configuration Endpoint
- **Endpoint**: `GET /api/v1/jobs/manage/form-config`
- **Output**: Hierarchical `JobFormConfigDto` containing section definitions, field types (`TEXT`, `SELECT`, `NUMBER`, `TEXTAREA`, `CHECKBOX`, `EMAIL`, `DATE`), default values, validation rules (`minLength`, `maxLength`, `minValue`, `maxValue`), and conditional visibility rules (`dependsOnFieldKey`, `operator`, `expectedValue`).

---

## 5. Field Definitions & Validation Behavior

### Section A — Job Overview
- **Title**: Required (2–255 characters). Cannot be whitespace-only.
- **Department**: Required for publication. Dropdown populated from standard corporate taxonomy (`Engineering`, `Product`, `Design`, `Marketing`, `Sales`, etc.). Defaults to `"General"` for individual job posters.
- **Employment Type**: Required dropdown (`Full-time`, `Part-time`, `Contract`, `Internship`, `Temporary`, `Freelance`).
- **Work Arrangement**: Required dropdown (`On-site`, `Hybrid`, `Remote`).
- **Experience Level**: Required dropdown (`Entry-level`, `Mid-level`, `Senior`, `Lead`, `Executive`).
- **Number of Vacancies**: Numeric (minimum 1, maximum 100).

### Section B — Job Description
- **Role Headline / Subtitle**: Optional (maximum 255 characters).
- **Job Summary**: Required for publication (10–2000 characters). Rendered safely as escaped text.
- **Core Responsibilities**: Optional (maximum 2000 characters).
- **Key Skills**: Comma-separated tags (maximum 1000 characters).

### Section C — Location & Work Arrangement
- **Base Location / City**: Required for publication (maximum 255 characters).
- **Remote Eligibility**: Conditionally displayed when `workMode == 'Remote'`. Allows recruiters to define hiring timezones or geographic boundaries.

### Section D — Compensation
- **Display Salary**: Checkbox toggle. Defaults to `false` (confidential).
- **Currency**: Conditionally visible when `displaySalary == true` (`INR`, `USD`, `EUR`, `GBP`, `SGD`).
- **Salary Range Min / Max**: Conditionally visible when `displaySalary == true`. Both client and server reject values if `salaryMin < 0`, `salaryMax < 0`, or `salaryMin > salaryMax`.
- **Formatted Salary Label**: Optional formatted string (e.g. `₹15 LPA - ₹25 LPA`).

### Section E — Experience & Qualifications
- **Target Experience Range**: Text description (e.g. `3-6 years`).
- **Education Requirements**: Dropdown (`Bachelor's Degree`, `Master's Degree`, `Doctorate / Ph.D.`, `Any / Not Specified`).

### Section F — Application Configuration
- **Application Deadline**: Optional date input. Defaults to 30-day listing validity.
- **Contact Email**: Optional recruiter notification email.
- **Mandatory Resume Upload**: Toggle switch (defaults to `true`).
- **Automated Acknowledgment Email**: Toggle switch (defaults to `true`).
- **Screening Form ID**: Optional linkage to Module 19 custom application forms.

### Section G — Review & Save
- **Read-Only Summary**: Real-time aggregated summary of all 6 previous sections.
- **Validation Banner**: Summarizes any missing required fields with anchor links.
- **Save Draft Action**: Persists work-in-progress state without blocking on incomplete sections.
- **Publish Requisition Action**: Validates all sections, enforces quotas, and transitions requisition to active discovery.

---

## 6. Draft Persistence & Recovery

### Backend Draft Model
- Canonical entity `JobPosting` stores drafts with `status = 'DRAFT'`.
- Drafts do **not** trigger quota enforcement:
  - Company accounts: cumulative job limits and concurrent active limits are bypassed.
  - Individual accounts: Free plan lifetime posting credit (1 post) is **not** consumed.

### Autosave Strategy
- **Debounced Save**: User input triggers debounced save (2,500ms debounce).
- **Concurrency Guard**: Subsequent saves pass the entity `@Version` column; concurrent overwrites throw `ObjectOptimisticLockingFailureException`.
- **Local Fallback**: Every edit saves a client snapshot to `localStorage` (`hyrr_job_draft_snapshot_{tenantId}`). If the user accidentally navigates away or reloads, the form engine detects the snapshot and restores state seamlessly.

---

## 7. Backend Endpoints and DTO Changes

### New and Updated REST Endpoints

| Method | Endpoint | Description | Auth / Security |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/jobs/manage/draft` | Persist new incomplete draft | Authenticated actor; tenant policy checked |
| `PUT` | `/api/v1/jobs/manage/draft/{id}` | Update existing draft | Ownership verified; optimistic lock checked |
| `GET` | `/api/v1/jobs/manage/drafts` | Retrieve paginated drafts for user/company | Tenant-scoped or user-scoped query |
| `POST` | `/api/v1/jobs/manage/{id}/publish`| Strictly validate & publish draft | Quota enforced; credit deducted; status set to ACTIVE |
| `GET` | `/api/v1/jobs/manage/form-config` | Dynamic form schema metadata | Public / Authenticated |

### DTOs Introduced
1. `JobDraftRequest`: Lenient request DTO with partial field definitions and relaxed `@NotBlank` constraints.
2. `JobFormConfigDto`: Root schema container for the dynamic form engine.
3. `JobFormSectionConfigDto`: Section metadata (key, title, description, displayOrder).
4. `JobFormFieldConfigDto`: Field metadata (key, label, widget type, options, validation rules, conditional rules).

---

## 8. Role and Ownership Security

- **Multi-Tenant Isolation**: Requests specifying `companyId` verify membership through `CompanyAccessPolicyService.enforceRecruitmentAccess(...)`. Cross-tenant draft modification attempts are rejected with `UnauthorizedException`.
- **Individual Poster Isolation**: Requisitions created without a `companyId` bind to `userId = authenticatedUserId`. Any attempt by another user to view or edit the draft is rejected with HTTP 401/403.
- **Quota Bypass Prevention**: Draft creation cannot be manipulated to consume or bypass quotas. Quota consumption occurs strictly inside a synchronized lock in `updateJobStatus` when transitioning from `DRAFT` to `ACTIVE` / `PUBLISHED`.

---

## 9. Database & Migrations

- **Canonical Table Preserved**: Reused `job_postings` table without any schema breakage.
- **Repository Methods Added**:
  - `JobPostingRepository.findByUserIdAndStatusIgnoreCase(Long userId, String status, Pageable pageable)`: Efficient draft lookup for individual posters.
- **Zero Destructive Operations**: No tables created or dropped; port 5432 and connection pools intact.

---

## 10. Frontend Architecture & JavaScript Integration

### Created Files
- `src/main/resources/static/js/components/job-form/job-form.js`: Reusable form wizard engine.
- `src/main/resources/static/js/components/job-form/job-form.css`: Modern styling with CSS variables, responsive grid, and accessible states.

### Integrated Workspaces
1. **Company Admin Workspace**:
   - `src/main/resources/static/app/company-admin/jobs/index.html`: Linked `job-form.css`.
   - `src/main/resources/static/app/company-admin/jobs/jobs.js`: Integrated `JobFormEngine` and wired the `#ca-btn-create-job` button.
2. **Recruiter Workspace**:
   - `src/main/resources/static/app/recruiter/script.js`: Replaced raw `prompt()` dialogs with canonical `jobsAdapter.createJob` routing.
3. **API Client**:
   - `src/main/resources/static/js/api/adapters/jobs.adapter.js`: Added `saveDraft`, `updateDraft`, `getDrafts`, `publishJob`, and `getJobFormConfig`.

---

## 11. Files Created or Modified

### Created Files
1. `src/main/java/com/hyrrapp/modules/jobs/dto/JobDraftRequest.java`
2. `src/main/java/com/hyrrapp/modules/jobs/dto/JobFormConfigDto.java`
3. `src/main/java/com/hyrrapp/modules/jobs/dto/JobFormSectionConfigDto.java`
4. `src/main/java/com/hyrrapp/modules/jobs/dto/JobFormFieldConfigDto.java`
5. `src/main/resources/static/js/components/job-form/job-form.css`
6. `src/main/resources/static/js/components/job-form/job-form.js`
7. `src/test/java/com/hyrrapp/modules/jobs/JobCreationFormAndDraftIntegrationTest.java`
8. `src/test/javascript/job-creation-form.test.mjs`
9. `docs/audits/jobs/module-05-dynamic-job-creation-forms-draft-management-input-validation.md`

### Modified Files
1. `src/main/java/com/hyrrapp/modules/jobs/dto/JobCreateRequest.java`
2. `src/main/java/com/hyrrapp/modules/jobs/dto/JobDtoMapper.java`
3. `src/main/java/com/hyrrapp/modules/jobs/service/JobManagementService.java`
4. `src/main/java/com/hyrrapp/modules/jobs/service/impl/JobManagementServiceImpl.java`
5. `src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java`
6. `src/main/java/com/hyrrapp/modules/superadmin/repository/JobPostingRepository.java`
7. `src/main/resources/static/js/api/adapters/jobs.adapter.js`
8. `src/main/resources/static/app/company-admin/jobs/index.html`
9. `src/main/resources/static/app/company-admin/jobs/jobs.js`
10. `src/main/resources/static/app/recruiter/script.js`

---

## 12. Automated Tests & Exact Results

### Backend Integration Tests (`JobCreationFormAndDraftIntegrationTest`)
- `WS5.01`: Saves draft with minimal incomplete fields (zero quota consumed) — **PASS**
- `WS5.02`: Saves draft with blank title defaulting to 'Untitled Draft' — **PASS**
- `WS5.03`: Rejects draft if minimum salary exceeds maximum salary — **PASS**
- `WS5.04`: Rejects draft if salary contains negative numbers — **PASS**
- `WS5.05`: Updates existing draft successfully preserving DRAFT status — **PASS**
- `WS5.06`: Rejects draft update on optimistic lock version mismatch — **PASS**
- `WS5.07`: Rejects draft update by unauthorized non-owner user — **PASS**
- `WS5.08`: Rejects publication when required fields are missing — **PASS**
- `WS5.09`: Rejects publication when description is missing — **PASS**
- `WS5.10`: Successfully publishes draft and enforces company quota — **PASS**
- `WS5.11`: Successfully publishes draft for individual poster and consumes credit — **PASS**
- `WS5.12`: Retrieves canonical 7-section form metadata configuration — **PASS**
- `WS5.13`: Controller draft and config endpoints return standardized ApiResponse — **PASS**

### Backend Regression Tests (`JobManagementServiceIntegrationTest`)
- 11 Module 04 integration tests (company creation, individual quota enforcement, status lifecycle transitions, retention guardrails on deletion, controller delegations) — **11/11 PASS**

**Total Backend Test Count**: 24 tests run, 0 failures, 0 errors. Exit Code: `0` (`BUILD SUCCESS`).

### Frontend Unit & Integration Tests (`job-creation-form.test.mjs` & `frontend-api-layer.test.mjs`)
- `job-creation-form.test.mjs`:
  - 5 tests for Dynamic Job Form Validation Engine — **5/5 PASS**
  - 3 tests for Conditional Section Rules & Visibility Evaluator — **3/3 PASS**
  - 1 test for Local Draft Storage & Crash Restoration Simulation — **1/1 PASS**
  - 4 tests for Frontend API Adapter Module 05 Integration (`saveDraft`, `updateDraft`, `publishJob`, `getJobFormConfig`) — **4/4 PASS**
- `frontend-api-layer.test.mjs`:
  - 27 tests across authentication, token security, httpClient, error normalization, and adapters — **27/27 PASS**

**Total Frontend Test Count**: 40 tests run, 0 failures, 0 errors. Exit Code: `0`.

---

## 13. Commands Executed and Exit Status

```bash
# 1. Backend Compilation & Test Execution
.\mvnw.cmd test "-Dtest=JobManagementServiceIntegrationTest,JobCreationFormAndDraftIntegrationTest"
# Result: [INFO] Tests run: 24, Failures: 0, Errors: 0, Skipped: 0
# Result: [INFO] BUILD SUCCESS
# Exit Code: 0

# 2. Module 05 Frontend Test Suite Execution
node src/test/javascript/job-creation-form.test.mjs
# Result: tests 13, pass 13, fail 0
# Exit Code: 0

# 3. Overall Frontend API Layer Regression Suite
node src/test/javascript/frontend-api-layer.test.mjs
# Result: tests 27, pass 27, fail 0
# Exit Code: 0
```

---

## 14. Known Issues and Blockers

- None. All requirements for Module 05 have been completed, verified, and integrated cleanly with existing architecture.

---

## 15. Dependencies on Future Modules

- **Module 06 (Job Details & Candidate Discovery Views)**: Will consume published jobs rendered by the Module 05 form engine.
- **Module 07 (Recruiter Job Requisition Workflows)**: Extends requisition assignment and approval routing on saved drafts.
- **Module 08 (Company Admin Multi-Requisition Operations)**: Batch lifecycle transitions and template duplication based on Module 05 drafts.
- **Module 17 (Subscription Metering & Quotas)**: Receives credit consumption events when drafts transition to `ACTIVE` / `PUBLISHED`.
- **Module 19 (Dynamic Application Question Engine)**: Links custom screening questionnaires via the `dynamicFormId` field configured in Section F.
- **Module 25 (Hiring Manager Collaborative Approvals)**: Implements approval sign-offs between `DRAFT` and `PUBLISHED` states.

---

## 16. Confirmation of Canonical Architecture Integrity

- [x] Canonical entity `com.hyrrapp.modules.superadmin.entity.JobPosting` verified and reused.
- [x] Canonical table `job_postings` verified and reused. Zero duplicate tables or shadow draft tables created.
- [x] PostgreSQL port **5432** untouched.
- [x] Zero destructive DDL commands executed.
- [x] No frontend frameworks (React, Angular, Vue) introduced; pure Vanilla JS, HTML5, and CSS used.
- [x] Zero AI functionality introduced.
- [x] All 24 backend integration tests pass.
- [x] All 40 frontend tests pass.

---
*End of Module 05 Implementation Report.*
