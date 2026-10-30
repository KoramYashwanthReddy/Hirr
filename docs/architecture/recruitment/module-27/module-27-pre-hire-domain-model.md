# Module 27 — Pre-Hire Domain Model & Entity Architecture

## 1. Entity-Relationship Overview

```mermaid
erDiagram
    PreHireRequirementTemplate ||--o{ PreHireVerificationCase : instantiates
    JobApplication ||--o| PreHireWorkflow : tracks
    JobOffer ||--o| PreHireWorkflow : binds
    PreHireWorkflow ||--|{ PreHireVerificationCase : contains
    PreHireVerificationCase ||--o{ PreHireEvidenceSubmission : receives
    PreHireWorkflow ||--o| FinalHiringConfirmation : achieves
    ApplicationDocument ||--o{ PreHireEvidenceSubmission : references
```

## 2. Detailed Entity Specifications

### 2.1 `PreHireRequirementTemplate`
- **Table**: `pre_hire_requirement_templates`
- **Purpose**: Defines configurable verification requirements either globally or per-company.
- **Key Attributes**:
  - `id`: Primary Key (BIGINT).
  - `companyId`: Tenant reference (nullable for platform standard defaults).
  - `requirementKey`: Unique identifier string (e.g. `ID_GOVT_PHOTO`, `DEGREE_VERIFICATION`).
  - `requirementName`: Human-readable name.
  - `category`: `PreHireRequirementCategory` enum.
  - `isMandatory`: Boolean indicating if blocking for final hiring confirmation.
  - `evidenceRequired`: Boolean indicating if document submission is expected.
  - `acceptableDocumentTypes`: Permitted file extensions (`PDF,PNG,JPEG`).
  - `displayOrder`: Sort order in onboarding checklist.
  - `isActive`: Soft-active flag.

### 2.2 `PreHireWorkflow`
- **Table**: `pre_hire_workflows`
- **Purpose**: The aggregate root orchestrating the pre-hire lifecycle for a specific application and candidate.
- **Key Attributes**:
  - `id`: Primary Key.
  - `companyId`: Tenant ID.
  - `applicationId`: Foreign Key to `job_applications`.
  - `candidateId`: Foreign Key to `users`.
  - `offerId`: Foreign Key to `job_offers`.
  - `offerVersion`: Integer snapshot of offer version.
  - `status`: `PreHireWorkflowStatus` (`INITIATED`, `IN_PROGRESS`, `READY_FOR_CONFIRMATION`, `CONFIRMED`, `BLOCKED`, `CANCELLED`).
  - `readinessStatus`: `FinalHiringReadinessStatus` calculation snapshot.
  - Metrics: `totalCases`, `verifiedCases`, `waivedCases`, `failedCases`, `pendingCases`.
  - `targetStartDate`: Target employment commencement date.
  - `completedAt` / `confirmedAt`: Completion timestamps.
  - `confirmedByUserId`: User ID of authorizing recruiter/hiring manager.

### 2.3 `PreHireVerificationCase`
- **Table**: `pre_hire_verification_cases`
- **Purpose**: Tracks compliance status and review outcome for an individual verification item.
- **Key Attributes**:
  - `id`: Primary Key.
  - `workflowId`: Foreign Key to `pre_hire_workflows`.
  - `companyId`: Tenant ID.
  - `requirementKey` / `requirementName` / `category`.
  - `isMandatory` / `evidenceRequired`.
  - `status`: `VerificationCaseStatus` (`NOT_STARTED`, `AWAITING_CANDIDATE_INFO`, `SUBMITTED`, `UNDER_REVIEW`, `ADDITIONAL_INFO_REQUIRED`, `VERIFIED`, `FAILED`, `WAIVED`, `CANCELLED`).
  - Review Audit: `reviewerUserId`, `reviewerName`, `reviewedAt`, `reviewNotes`, `failureReason`.
  - Waiver Audit: `isWaived`, `waiverReason`, `waivedByUserId`, `waivedByName`, `waivedAt`.
  - `dueDate`: Due date for candidate completion.

### 2.4 `PreHireEvidenceSubmission`
- **Table**: `pre_hire_evidence_submissions`
- **Purpose**: Stores historical evidence uploads submitted by the candidate for a specific verification case.
- **Key Attributes**:
  - `id`: Primary Key.
  - `caseId`: Foreign Key to `pre_hire_verification_cases`.
  - `candidateId` / `companyId`.
  - `documentId`: Foreign Key to Module 19 `application_documents` (optional).
  - `documentName` / `documentType` / `submissionNotes`.
  - `submittedAt`: Submission timestamp.
  - `status`: Review status string (`SUBMITTED`, `ACCEPTED`, `REJECTED`).

### 2.5 `FinalHiringConfirmation`
- **Table**: `final_hiring_confirmations`
- **Purpose**: Durable, immutable audit record of authorized employment confirmation.
- **Key Attributes**:
  - `id`: Primary Key.
  - `workflowId` / `applicationId` / `candidateId` / `companyId` / `offerId` / `offerVersion`.
  - `confirmedByUserId` / `confirmedByName` / `confirmedAt`.
  - `confirmationNotes`: Authorized notes.
  - `idempotencyKey`: Unique constraint string ensuring duplicate submission safety.
  - `downstreamHandoffStatus`: HRIS handoff status (`COMPLETED`).

