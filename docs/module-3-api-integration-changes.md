# Module 3 — API Integration Changes

## API Contracts Overview
Module 3 integrates the new persistent models into the REST endpoints established in Modules 1 and 2, enhancing response payloads with governing workflow version metadata, evidence documents, and review history.

---

## Enhanced API Endpoints

### 1. `GET /api/v1/company/workflow/active`
Retrieves the active verification case for the authenticated Company Owner.
- **Enhanced Response Fields**:
  - `caseNumber`: Authoritative public case identifier (`CASE-2026-00001`).
  - `workflowVersionId`: ID of governing workflow version.
  - `workflowVersionNumber`: Integer version number (e.g. `1`).
  - `workflowName`: Name of governing workflow definition.
  - `decisionReason`: Final compliance decision justification.
  - `finalDecisionAt`: Final adjudication timestamp.
  - `reopenedAt`, `reopenedBy`, `reopenedReason`: Reopening metadata for cases undergoing reverification.
  - `stages[].evidenceMetadata`: Array of uploaded statutory documents.
  - `stages[].reviews`: Array of authorized compliance determinations and directives.

### 2. `GET /api/v1/company/workflow/{companyId}/history`
Retrieves the chronological audit transition trail for a company's verification case.
- **Enhanced Response Fields**:
  - `id`: Unique audit event ID.
  - `action`: State transition verb (`STAGE_SUBMITTED`, `STAGE_APPROVED`, `STAGE_REOPENED`).
  - `stage`: Target stage key.
  - `actorEmail`: Masked or authorized actor email.
  - `actorType`: Context (`USER`, `REVIEWER`, `SUPER_ADMIN`, `SYSTEM`).
  - `previousStatus`: Status prior to transition.
  - `newStatus`: Status following transition.
  - `reason`: Rationale or policy justification.
  - `correlationId`: Distributed trace token (e.g. `REQ-8e92f1b4`).
  - `createdAt`: Immutable ISO-8601 timestamp.

### 3. `POST /api/v1/superadmin/workflow/cases/{caseId}/stages/{stageKey}/review`
Super Admin / Compliance Officer endpoint to adjudicate a specific verification stage.
- **Request Body**:
  ```json
  {
    "decision": "APPROVE | REQUEST_CHANGES | REJECT",
    "notes": "Internal compliance remarks",
    "reason": "Official applicant directive",
    "requestedFields": ["cin", "incorporationCertificate"]
  }
  ```
- **Persistence Changes**:
  - Automatically persists `VerificationReview` with `stageKey`, `decisionType`, `internalNotes`, and `applicantFeedback`.
  - Records transition in `VerificationAuditEvent` with `correlationId` and `actorType: REVIEWER`.
  - Unlocks downstream stages or activates company upon satisfying all mandatory stages.

### 4. `POST /api/v1/superadmin/workflow/cases/{caseId}/reopen`
Super Admin endpoint to reopen a case or specific stage for reverification.
- **Request Body**:
  ```json
  {
    "stageKey": "TAX_GST",
    "reason": "Annual statutory compliance audit review"
  }
  ```
- **Persistence Changes**:
  - Sets `reopenedAt`, `reopenedBy`, `reopenedReason` on `CompanyVerificationCase`.
  - Reverts stage status to `IN_PROGRESS` and case status to `UNDER_REVIEW`.
  - Logs `STAGE_REOPENED` or `CASE_REOPENED` audit event.
