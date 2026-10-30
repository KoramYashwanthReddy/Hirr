# Module 27 — Frontend Integration Report

## 1. Overview
In alignment with the HirrApp architectural guidelines, Module 27 provides pure **Vanilla JavaScript** frontend adapters with zero third-party framework dependencies, ensuring fast load times and clean UI embedding.

## 2. Delivered Client Adapters

### 2.1 Recruiter Workspace Adapter
- **File**: `src/main/resources/static/app/recruiter/pre-hire-verification.api.js`
- **Global Object**: `window.PreHireVerificationApi`
- **Core Methods**:
  - `createWorkflow(companyId, applicationId, targetStartDate, notes)`: Initiates onboarding verification.
  - `getWorkflowById(companyId, workflowId)`: Loads workflow details with cases.
  - `getWorkflowByApplicationId(companyId, applicationId)`: Fetches workflow for a pipeline application.
  - `reviewCase(companyId, caseId, status, reviewNotes, failureReason)`: Submits recruiter review outcome.
  - `waiveCase(companyId, caseId, waiverReason)`: Grants an authorized prerequisite exception.
  - `evaluateReadiness(companyId, workflowId)`: Queries server-side readiness evaluation.
  - `confirmFinalHiring(companyId, workflowId, confirmationNotes, idempotencyKey)`: Executes hiring confirmation.
- **UI Component Helpers**:
  - `renderStatusBadge(status, isWaived)`: Returns color-coded CSS status pills (`VERIFIED`, `FAILED`, `WAIVED`, `ACTION NEEDED`, `UNDER REVIEW`).
  - `renderReadinessAlert(readiness)`: Generates actionable banners displaying completed counts or active blocker lists.

### 2.2 Candidate Portal Adapter
- **File**: `src/main/resources/static/app/user/candidate-pre-hire.api.js`
- **Global Object**: `window.CandidatePreHireApi`
- **Core Methods**:
  - `getMyWorkflow()`: Retrieves candidate's active onboarding workflow and checklist.
  - `submitEvidence(caseId, documentId, documentName, documentType, candidateNotes)`: Submits verification evidence.
  - `getCaseEvidence(caseId)`: Loads submission history for a case.
- **UI Component Helpers**:
  - `renderChecklistCard(vCase)`: Renders interactive checklist cards with status pills, mandatory badges, and reviewer feedback.
  - `renderStatusPill(status, isWaived)`: Standardized visual status indicators for candidate cards.

## 3. JWT Authentication & Error Handling
- Adapters automatically retrieve JWT authentication tokens from `localStorage` or `sessionStorage` and inject `Authorization: Bearer <token>` headers.
- Standardized error handling unwraps API error messages and HTTP status codes for intuitive modal notifications in the recruitment portal.

