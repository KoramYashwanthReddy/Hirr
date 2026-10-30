# HirrApp Module 13 — Security & Data Integrity Architecture Report

## 1. Threat Modeling & Attack Surface Analysis

The recruitment application submission pipeline handles sensitive personal identifiable information (PII), candidate documents, and state machine transitions. The following security controls protect this subsystem:

| Threat Vector | Attack Scenario | Mitigation Strategy | Implemented Control |
| :--- | :--- | :--- | :--- |
| **Mass Assignment** | Attacker injects `"status": "OFFER"` or `"salary": 250000` into POST payload. | Restrict input DTOs to candidate-controlled fields only. | `JobApplicationSubmissionRequest` accepts only resume reference, dynamic form answers, and cover letter notes. Privilege fields are set server-side. |
| **Document Hijacking** | Attacker specifies another user's `resumeDocumentId` in application payload. | Enforce document ownership validation against session identity. | `userDocumentRepository.findByIdAndUserIdAndActiveTrue(docId, user.getId())` ensures candidates cannot attach foreign documents. |
| **Active Duplicate Race** | Attacker fires 50 concurrent requests simultaneously to bypass duplicate check. | Database-enforced partial unique constraint + pessimistic row locking. | `JobPostingRepository.findByIdForUpdate` serializes job submissions; `uk_active_job_application` rejects parallel inserts. |
| **Inactive / Suspended User Submission** | Terminated or suspended user tries to apply for positions. | Mandatory account status verification before processing. | `user.isEnabled() && user.isActive() && !user.isDeleted()` checked prior to submission processing. |
| **Historical Data Tampering** | Candidate updates name/email in profile after application submission to deceive hiring team. | Immutable snapshotting on `job_applications`. | Candidate name, email, and phone snapshotted into `candidate_name_snapshot`, `candidate_email_snapshot`, `candidate_phone_snapshot` at submission time. |
| **Audit Ledger Erasure** | Application row is deleted, erasing cumulative submission statistics. | Decoupled durable submission ledger without foreign key cascade. | `JobApplicationSubmissionLedger` retains cumulative submission counts and SHA-256 hashes independently. |

---

## 2. Authentication & Authorization Enforcement

- **Identity Resolution**: Identity is extracted strictly from the cryptographic `UserPrincipal` injected by Spring Security's `JwtAuthenticationFilter`.
- **Role Verification**: Candidate submission endpoints require authenticated accounts (`ROLE_USER` / `ROLE_CANDIDATE`).
- **Tenant Isolation**: When an application is created, `companyId` is bound strictly from the authoritative `JobPosting` record, ensuring multi-tenant recruitment separation.

---

## 3. Cryptographic Fingerprinting & Idempotency Storage

### 3.1 Idempotency Key Handling
Clients can submit `Idempotency-Key` headers (up to 255 characters).
1. `idempotencyKeyHash`: SHA-256 digest of clean key.
2. `requestHash`: SHA-256 digest of `jobId + ":" + json(request)`.
3. Stored in `job_application_submission_ledger`:
```sql
CREATE TABLE IF NOT EXISTS job_application_submission_ledger (
    id BIGSERIAL PRIMARY KEY,
    job_id BIGINT NOT NULL,
    application_id BIGINT,
    applicant_user_id BIGINT,
    idempotency_key_hash VARCHAR(64),
    request_hash VARCHAR(64),
    record_type VARCHAR(20) NOT NULL DEFAULT 'SUBMISSION',
    submission_count BIGINT NOT NULL DEFAULT 1,
    submitted_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
```

### 3.2 Anti-Tamper Idempotency Verification
If a candidate or automated script re-uses an `Idempotency-Key` with altered payload parameters, the system detects the hash mismatch and throws `IdempotencyConflictException` (HTTP 409 Conflict):
*"This Idempotency-Key has already been used with a different application request."*

---

## 4. Privacy & Compliance

- **GDPR / CCPA Candidate Data Governance**: Candidates can withdraw applications at any time (`POST /api/v1/applications/{id}/withdraw`).
- **Data Retention & Snapshots**: Application history is preserved for recruiter audit compliance while respecting candidate account state.
- **Auditing**: Every status change generates an immutable record in `application_status_history` recording actor user, timestamp, previous status, new status, and reason.

