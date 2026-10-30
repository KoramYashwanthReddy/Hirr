# Module 19 — Evidence Verification & Access Policy Report

## 1. Scope & Objective

This report details the evidence lifecycle, controlled verification workflows, reviewer permissions, and access governance for candidate recruitment evidence.

---

## 2. Evidence Verification Lifecycle

A core enterprise principle of HirrApp is that:
> **An uploaded document is NOT automatically verified evidence.**

Candidates often upload educational transcripts, degree certificates, or third-party diplomas. These documents enter the system in an unverified state until an authorized human reviewer authenticates them.

```mermaid
stateDiagram-v2
    [*] --> UNVERIFIED : Candidate Uploads Evidence
    UNVERIFIED --> PENDING_REVIEW : Recruiter Triages Dossier
    PENDING_REVIEW --> VERIFIED : Reviewer Validates Authenticity
    PENDING_REVIEW --> REJECTED : Reviewer Disqualifies Document
    UNVERIFIED --> VERIFIED : Direct Verification
    UNVERIFIED --> REJECTED : Direct Rejection
    VERIFIED --> [*] : Verified Evidence
    REJECTED --> [*] : Disqualified Evidence
```

---

## 3. Reviewer Action Semantics

### 3.1 Verification (`POST /api/recruitment/documents/{id}/verify`)
- **Authority**: Caller must have `UPDATE_JOB` or recruitment management privileges for the company owning the application.
- **Payload**: Optional verification notes (e.g., `"Verified with university credentials portal"`).
- **Mutations**:
  * `verificationStatus = DocumentVerificationStatus.VERIFIED`
  * `verifiedByUserId = user.getId()`
  * `verifiedAt = LocalDateTime.now()`
  * `verificationNotes = notes`
- **Audit**: Durable log emitted to `SuperAdminAuditLog` (`VERIFY_APPLICATION_DOCUMENT`).

### 3.2 Rejection (`POST /api/recruitment/documents/{id}/reject`)
- **Authority**: Authorized company reviewer.
- **Payload**: Mandatory `reason` (`RejectDocumentRequest`). Blank reasons throw validation errors (`400 Bad Request`).
- **Mutations**:
  * `verificationStatus = DocumentVerificationStatus.REJECTED`
  * `verifiedByUserId = user.getId()`
  * `verifiedAt = LocalDateTime.now()`
  * `verificationNotes = "[REJECTED]: " + reason`
- **Audit**: Durable log emitted to `SuperAdminAuditLog` (`REJECT_APPLICATION_DOCUMENT`).

---

## 4. Role Authorization Matrix

| Actor Role | Upload Profile Resume | Upload App Attachment | Download Own Document | Download Company App Doc | Verify Evidence | Reject Evidence | Deactivate Doc |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **CANDIDATE** | Yes | Yes (Own App) | Yes (Own) | No | No | No | Yes (Own) |
| **RECRUITER** | No | Yes (Company App) | No | Yes (Company App) | Yes | Yes | Yes (Company) |
| **HIRING_MANAGER** | No | Yes (Company App) | No | Yes (Company App) | Yes | Yes | Yes (Company) |
| **INTERVIEWER** | No | No | No | Yes (Assigned App) | No | No | No |
| **OTHER TENANT** | No | No | No | **DENIED (403)** | **DENIED (403)** | **DENIED (403)** | **DENIED (403)** |
| **ANONYMOUS** | **DENIED (401)** | **DENIED (401)** | **DENIED (401)** | **DENIED (401)** | **DENIED (401)** | **DENIED (401)** | **DENIED (401)** |

