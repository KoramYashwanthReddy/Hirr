# Module 18 — API Contract Specification

## 1. Scope & Objective

This document provides the complete REST API contract for Module 18 Recruitment Task Management and Workflow Automation.

---

## 2. Authentication & Authorization Guardrails

- All endpoints are rooted under `/api/recruitment/tasks` or `/api/recruitment/workflow` (aliased under `/api/v1/...`).
- Endpoints require JWT Bearer authentication.
- Access is restricted via `@PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")`.
- Active company membership is strictly resolved and verified against the target company.

---

## 3. Endpoints Specification

### 3.1 Assign Task
- **Route**: `POST /api/recruitment/tasks/assign`
- **Query Params**: `companyId` (optional, defaults to active company)
- **Request Body**:
  ```json
  {
    "applicationId": 501,
    "jobId": 201,
    "assigneeId": 102,
    "assigneeRole": "HIRING_MANAGER",
    "taskType": "APPLICATION_SCREENING",
    "dueAt": "2026-11-01T12:00:00",
    "notes": "Please review candidate technical qualifications"
  }
  ```
- **Response**: `200 OK` with `ApiResponse<RecruitmentTaskAssignmentDto>`.

### 3.2 Update Task Status
- **Route**: `PATCH /api/recruitment/tasks/{id}/status`
- **Query Params**: `companyId`, `status` (`PENDING`, `IN_PROGRESS`, `COMPLETED`, `CANCELLED`, `OVERDUE`), `notes` (optional)
- **Response**: `200 OK` with `ApiResponse<RecruitmentTaskAssignmentDto>`.

### 3.3 Reassign Task
- **Route**: `PUT /api/recruitment/tasks/{id}/reassign`
- **Query Params**: `companyId`
- **Request Body**:
  ```json
  {
    "newAssigneeId": 103,
    "newAssigneeRole": "HIRING_MANAGER",
    "newDueAt": "2026-11-05T18:00:00",
    "notes": "Reassigned due to team capacity"
  }
  ```
- **Response**: `200 OK` with `ApiResponse<RecruitmentTaskAssignmentDto>`.

### 3.4 Cancel Task
- **Route**: `POST /api/recruitment/tasks/{id}/cancel`
- **Query Params**: `companyId`
- **Request Body**:
  ```json
  {
    "reason": "Candidate withdrew application"
  }
  ```
- **Response**: `200 OK` with `ApiResponse<RecruitmentTaskAssignmentDto>`.

### 3.5 Scan Overdue Tasks
- **Route**: `POST /api/recruitment/tasks/overdue/scan`
- **Query Params**: `companyId`
- **Response**: `200 OK` with `ApiResponse<Integer>` returning the count of tasks transitioned to `OVERDUE`.

### 3.6 Get My Tasks
- **Route**: `GET /api/recruitment/tasks/my`
- **Query Params**: `page`, `size`, `status` (optional)
- **Response**: `200 OK` with `ApiResponse<PageResponse<RecruitmentTaskAssignmentDto>>`.

### 3.7 Get Company Tasks
- **Route**: `GET /api/recruitment/tasks/company`
- **Query Params**: `companyId`, `page`, `size`, `status` (optional)
- **Response**: `200 OK` with `ApiResponse<PageResponse<RecruitmentTaskAssignmentDto>>`.

### 3.8 Get Workflow Summary
- **Route**: `GET /api/recruitment/tasks/summary`
- **Query Params**: `companyId`
- **Response**: `200 OK` with `ApiResponse<RecruitmentWorkflowSummaryDto>`.

### 3.9 Get SLA Metrics
- **Route**: `GET /api/recruitment/tasks/sla`
- **Query Params**: `companyId`
- **Response**: `200 OK` with `ApiResponse<RecruitmentSlaMetricsDto>`.

### 3.10 Get Workflow Rules
- **Route**: `GET /api/recruitment/workflow/rules`
- **Query Params**: `companyId`
- **Response**: `200 OK` with `ApiResponse<List<RecruitmentWorkflowRuleDto>>`.

### 3.11 Execute Automated Workflow Action
- **Route**: `POST /api/recruitment/workflow/applications/{applicationId}/action`
- **Query Params**: `companyId`
- **Request Body**:
  ```json
  {
    "triggerEvent": "SCREENING_EVALUATED",
    "defaultAssigneeId": 102,
    "defaultAssigneeRole": "INTERVIEWER",
    "overrideNotes": "Automated workflow batch trigger"
  }
  ```
- **Response**: `200 OK` with `ApiResponse<RecruitmentWorkflowExecutionResultDto>`.

