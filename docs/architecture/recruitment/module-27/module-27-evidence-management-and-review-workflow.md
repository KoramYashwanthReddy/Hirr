# Module 27 — Evidence Management & Review Workflow

## 1. Overview
The pre-hire evidence subsystem enables candidates to fulfill onboarding prerequisites through authenticated, tenant-isolated evidence submissions, while providing recruiters with comprehensive review and audit capabilities.

## 2. Evidence Submission Architecture
Candidates can submit verification evidence via two primary mechanisms:
1. **Direct File Reference to Module 19 Document**:
   - The candidate uploads a document via Module 19 (`ApplicationDocumentService`), which validates MIME types, file sizes, and malware signatures.
   - The pre-hire service links `PreHireEvidenceSubmission.documentId` to the verified `ApplicationDocument.id`.
   - The service enforces strict candidate ownership: the document's `candidateId` must match the authenticated candidate user ID.
2. **Metadata & Structured Disclosures**:
   - For items such as confidentiality attestations or references, the candidate provides structured text notes and file metadata directly.

## 3. Reviewer Workflow & Authorization
- Only authenticated recruiters, hiring managers, company admins, or super admins associated with the hiring company can review cases.
- The review endpoint (`POST /api/v1/recruitment/pre-hire/cases/{caseId}/review`) enforces:
  - Allowed status values: `VERIFIED`, `FAILED`, `ADDITIONAL_INFO_REQUIRED`.
  - Mandatory `failureReason` when recording `FAILED`.
  - Immutable reviewer audit attribution: captures reviewer user ID, reviewer name snapshot, and review timestamp.

## 4. Exceptions, Waivers & Overrides
- When business exceptions occur (e.g., candidate cannot produce an old degree certificate but has 15 years of industry experience and VP approval), HirrApp supports explicit waivers via `POST /api/v1/recruitment/pre-hire/cases/{caseId}/waive`.
- **Waiver Invariants**:
  - `waiverReason` is mandatory and cannot be blank.
  - Case status transitions to `WAIVED`.
  - `isWaived` boolean flag is set to `true`.
  - Captures `waivedByUserId`, `waivedByName`, and `waivedAt`.
  - Prevents silent overwriting: the audit history clearly records that the prerequisite was waived rather than verified.

