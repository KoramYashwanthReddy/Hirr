# Module 2 — API Contracts

## 1. Overview
All verification endpoints follow the platform standard `ApiResponse<T>` envelope:
```json
{
  "success": true,
  "message": "Operation description",
  "data": { ... },
  "timestamp": "2026-10-14T08:00:00Z"
}
```

## 2. Company Owner Workflow Endpoints (`CompanyVerificationController`)
Base Path: `/api/company-verification`

### 2.1. Get Active Workflow Case
- **Method**: `GET /workflow`
- **Auth**: Authenticated User (Company Member)
- **Response**: `ApiResponse<ActiveWorkflowCaseDto>`
  Contains `caseId`, `companyId`, `caseStatus`, `workflowCode`, `versionNumber`, and `stages` list with current statuses and unlock states.

### 2.2. Get Stage Details
- **Method**: `GET /workflow/stages/{stageKey}`
- **Auth**: Authenticated User (Company Member)
- **Response**: `ApiResponse<StageExecutionDto>`
  Contains stage metadata, prerequisites status, required fields, and current saved `stageData`.

### 2.3. Start Stage
- **Method**: `POST /workflow/stages/{stageKey}/start`
- **Auth**: Authenticated User (Company Member)
- **Response**: `ApiResponse<StageExecutionDto>`
  Transitions stage from `NOT_STARTED` to `IN_PROGRESS` if prerequisites are met.

### 2.4. Save Draft Stage Data
- **Method**: `POST /workflow/stages/{stageKey}/save`
- **Auth**: Authenticated User (Company Member)
- **Request Body**: `SaveStageDataRequest` (`stageData` map)
- **Response**: `ApiResponse<StageExecutionDto>`
  Saves draft without validating required fields.

### 2.5. Submit Stage for Review
- **Method**: `POST /workflow/stages/{stageKey}/submit`
- **Auth**: Authenticated User (Company Member)
- **Request Body**: `SubmitStageRequest` (`stageData` map, `declarationAccepted`)
- **Response**: `ApiResponse<StageExecutionDto>`
  Validates required fields, moves stage to `SUBMITTED`, and updates case to `UNDER_REVIEW`.

### 2.6. Get Workflow Audit History
- **Method**: `GET /workflow/history`
- **Auth**: Authenticated User (Company Member)
- **Response**: `ApiResponse<List<VerificationAuditLogDto>>`
  Returns chronological timeline of transitions for the company's case.

## 3. Reviewer Adjudication Endpoints (`CompanyVerificationController`)
Base Path: `/api/company-verification`

### 3.1. Adjudicate Stage
- **Method**: `POST /workflow/stages/{stageKey}/review`
- **Auth**: `ROLE_ADMIN` or `ROLE_SUPER_ADMIN`
- **Request Body**: `StageReviewDecisionRequest`
  ```json
  {
    "decision": "APPROVED", // or "ACTION_REQUIRED" / "REJECTED"
    "remarks": "Incorporation certificate verified against MCA records.",
    "actionItems": []
  }
  ```
- **Response**: `ApiResponse<StageExecutionDto>`
  Enforces Anti-Self-Approval. Unlocks downstream stages or moves case to `ACTION_REQUIRED`.

### 3.2. Reopen Completed Workflow Stage
- **Method**: `POST /workflow/stages/{stageKey}/reopen`
- **Auth**: `ROLE_SUPER_ADMIN`
- **Request Body**: `ReopenWorkflowRequest` (`reopenReason`)
- **Response**: `ApiResponse<StageExecutionDto>`
  Audited reopening of a previously approved stage.

## 4. Super Admin Workflow Configuration Endpoints (`VerificationWorkflowConfigController`)
Base Path: `/api/admin/verification-workflows`
Authorization: `ROLE_ADMIN` or `ROLE_SUPER_ADMIN`

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/` | List all workflow definitions with versions |
| `GET` | `/{id}` | Get workflow definition by ID (optional `?version=X`) |
| `GET` | `/active` | Get currently active production workflow |
| `POST` | `/` | Create new workflow definition draft |
| `POST` | `/{id}/versions` | Fork new draft version from existing workflow |
| `PUT` | `/versions/{versionId}/stages` | Update draft version stages |
| `POST` | `/versions/{versionId}/validate` | Validate workflow DAG integrity |
| `POST` | `/validate-stages` | Validate in-memory stage definitions |
| `POST` | `/versions/{versionId}/publish` | Publish and activate workflow version |
| `POST` | `/preview` | Simulate workflow evaluation for corporate profile |
