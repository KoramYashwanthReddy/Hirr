# Module 27 — REST API Contract

## 1. Recruiter Endpoints (`/api/v1/recruitment/pre-hire`)

### 1.1 `POST /workflows`
- **Description**: Initiates a pre-hire verification workflow for an accepted offer.
- **Query Params**: `companyId` (Long, optional if resolved via user membership).
- **Request Body**:
  ```json
  {
    "applicationId": 501,
    "targetStartDate": "2026-11-15",
    "notes": "Fast-track onboarding",
    "customRequirementTemplateIds": []
  }
  ```
- **Response**: `ApiResponse<PreHireWorkflowDto>`

### 1.2 `GET /workflows/{id}`
- **Description**: Retrieves workflow details with all verification cases and submissions.
- **Query Params**: `companyId` (Long, optional).
- **Response**: `ApiResponse<PreHireWorkflowDto>`

### 1.3 `GET /workflows/application/{applicationId}`
- **Description**: Retrieves workflow associated with a specific job application.
- **Response**: `ApiResponse<PreHireWorkflowDto>`

### 1.4 `POST /cases/{caseId}/review`
- **Description**: Reviews a verification case (`VERIFIED`, `FAILED`, or `ADDITIONAL_INFO_REQUIRED`).
- **Request Body**:
  ```json
  {
    "status": "VERIFIED",
    "reviewNotes": "Credentials authenticated against national database.",
    "failureReason": null
  }
  ```
- **Response**: `ApiResponse<PreHireVerificationCaseDto>`

### 1.5 `POST /cases/{caseId}/waive`
- **Description**: Authorizes an explicit waiver for a prerequisite check.
- **Request Body**:
  ```json
  {
    "waiverReason": "VP Engineering approved waiver based on prior tenure."
  }
  ```
- **Response**: `ApiResponse<PreHireVerificationCaseDto>`

### 1.6 `GET /workflows/{id}/readiness`
- **Description**: Authoritatively evaluates hiring readiness on the backend.
- **Response**: `ApiResponse<PreHireReadinessEvaluationDto>`

### 1.7 `POST /workflows/{id}/confirm-hiring`
- **Description**: Authorizes final hiring confirmation and transitions application to `HIRED`.
- **Request Body**:
  ```json
  {
    "confirmationNotes": "All pre-hire verification completed satisfactorily.",
    "idempotencyKey": "KEY-CONFIRM-901"
  }
  ```
- **Response**: `ApiResponse<FinalHiringConfirmationDto>`

---

## 2. Candidate Endpoints (`/api/v1/candidate/pre-hire`)

### 2.1 `GET /my-workflow`
- **Description**: Retrieves the authenticated candidate's active onboarding workflow and checklist.
- **Response**: `ApiResponse<PreHireWorkflowDto>`

### 2.2 `POST /cases/{caseId}/submit-evidence`
- **Description**: Submits evidence for a verification prerequisite check.
- **Request Body**:
  ```json
  {
    "documentId": 105,
    "documentName": "Government_Passport.pdf",
    "documentType": "PASSPORT",
    "candidateNotes": "Attached passport info page valid through 2030."
  }
  ```
- **Response**: `ApiResponse<PreHireEvidenceSubmissionDto>`

### 2.3 `GET /cases/{caseId}/evidence`
- **Description**: Retrieves submission history for a verification case.
- **Response**: `ApiResponse<List<PreHireEvidenceSubmissionDto>>`

