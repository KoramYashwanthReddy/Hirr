# HirrApp Module 74 — Implementation Architecture Map

## Investigation Evidence, Confidentiality Controls & Authorized Enforcement

**Project:** HirrApp  
**System:** Ultimate Enterprise Support System  
**Phase:** Phase 15 — Trust, Safety & Confidential Investigations  
**Module:** 74 of 120  
**Canonical Module Title:** Investigation Evidence, Confidentiality Controls & Authorized Enforcement  
**Implementation Type:** Enterprise-grade full-stack implementation  
**Dependencies:** Module 71 (Trust & Safety Investigations), Module 72 (Recruitment Integrity), Module 73 (Misconduct Reporting)  
**Strict Boundary:** Module 75 (Appeals, Repeat-Offender Analysis & Trust & Safety Audit Reporting) remains strictly unimplemented.

---

### 1. Architectural Scope & Invariants

Module 74 introduces the central evidence registry, cryptographic integrity verification, granular confidentiality policies, scoped access grants, and authorized enforcement execution engine.

#### Core Invariants:
1. **Evidence Non-Presumption Invariant**:
   Registration of evidence does not constitute proof of an allegation. Evidence items are neutral investigation artifacts whose relevance and veracity are adjudicated during investigation review.
2. **Cryptographic Content Integrity Invariant**:
   Stored binary attachments and snapshot payloads calculate a SHA-256 digest at registration. Verification compares real-time byte digests against the registered hash, flagging any discrepancies without silent overwrite or automated data destruction.
3. **Separation of Duties (SoD) Invariant**:
   Enforcement actions affecting platform entities (`JOB_POSTING`, `COMPANY`, `USER`, `RECRUITER`) require dual-control sign-off. The investigator recommending an action cannot approve it. Approvals are strictly restricted to Manager (`ROLE_TRUST_SAFETY_MANAGER`) and Super Admin (`ROLE_SUPER_ADMIN`) tiers.
4. **Idempotent Enforcement Execution**:
   Enforcement execution requires valid approval and is guarded by unique idempotency keys (`idempotencyKey`). Re-executions or retries never duplicate downstream moderation commands.
5. **Auditor Zero-Mutation Guard**:
   Users with `ROLE_SUPPORT_AUDITOR` or `ROLE_SUPPORT_QUALITY_AUDITOR` possess strict read-only access. Any attempt to register evidence, alter classifications, issue access grants, approve enforcement, or trigger execution is rejected with `AccessDeniedException`.
6. **Cross-Tenant & Reporter Isolation**:
   Reporters, candidates, recruiters, and company administrators have zero access to Trust & Safety investigation evidence workspaces. Evidence is strictly confined to authorized Trust & Safety specialists and explicit grant holders.

---

### 2. Database Schema Components (`V285_1`)

1. **`trust_safety_evidence_items`**:
   Authoritative registry for investigation evidence artifacts, capturing reference (`EVD-YYYY-XXXX`), investigation reference, evidence type, source type, sensitivity level, status, storage key, file metadata, SHA-256 digest, and verification timestamps.
2. **`trust_safety_evidence_integrity_logs`**:
   Audit log of cryptographic hash verifications, recording expected vs. computed digest, verification status (`VERIFIED`, `INTEGRITY_MISMATCH`, `SOURCE_UNAVAILABLE`), verifying actor, notes, and timestamp.
3. **`trust_safety_evidence_handling_history`**:
   Append-only chain-of-custody tracking for all lifecycle events (`REGISTERED`, `METADATA_UPDATED`, `STATUS_CHANGED`, `SENSITIVITY_CHANGED`, `INTEGRITY_VERIFIED`, `INTEGRITY_FAILED`, `ACCESS_RETRIEVED`, `RESTRICTED`, `ARCHIVED`).
4. **`trust_safety_access_grants`**:
   Time-bounded, operation-scoped access delegations (`GRNT-YYYY-XXXX`) permitting designated users specific capabilities (`VIEW_METADATA`, `RETRIEVE_CONTENT`, `VERIFY_INTEGRITY`) with mandatory justification, expiration, and revocation tracking.
5. **`trust_safety_enforcement_actions`**:
   Authoritative enforcement recommendations and execution records (`ENF-YYYY-XXXX`) linking proposed sanctions, policy reason codes, factual rationale, evidence references, approval audit trails, and downstream execution outcomes with idempotency protection.

---

### 3. Service Layer Architecture

- **`InvestigationEvidenceService`**:
  Manages evidence registration, file validation, storage integration (`SupportAttachmentStorageService`), metadata updates, and status transitions.
- **`EvidenceIntegrityService`**:
  Performs real-time SHA-256 cryptographic digest calculation, verifies byte-level integrity, flags tampering or missing files, and logs verification audits.
- **`ConfidentialityAccessService`**:
  Evaluates granular access permissions across `STANDARD_INTERNAL`, `CONFIDENTIAL`, and `HIGHLY_RESTRICTED` sensitivity tiers; issues, validates, and revokes scoped access grants.
- **`AuthorizedEnforcementService`**:
  Orchestrates dual-control enforcement proposals, separation-of-duties review, and idempotent execution via existing moderation domain services (`SuperAdminJobService`, `SuperAdminCompanyService`).

