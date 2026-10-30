# Module 27 — Verification Case Lifecycle & State Machine

## 1. Verification Case State Machine
Each `PreHireVerificationCase` follows a strict deterministic lifecycle:

```mermaid
stateDiagram-v2
    [*] --> AWAITING_CANDIDATE_INFO : Evidence Required
    [*] --> NOT_STARTED : No Evidence Required
    
    NOT_STARTED --> UNDER_REVIEW : Recruiter Begins Check
    AWAITING_CANDIDATE_INFO --> SUBMITTED : Candidate Submits Evidence
    
    SUBMITTED --> UNDER_REVIEW : Recruiter Reviews
    SUBMITTED --> VERIFIED : Reviewer Approves
    SUBMITTED --> FAILED : Reviewer Rejects (Mandatory Reason)
    SUBMITTED --> ADDITIONAL_INFO_REQUIRED : Reviewer Requests Update
    
    UNDER_REVIEW --> VERIFIED : Reviewer Approves
    UNDER_REVIEW --> FAILED : Reviewer Rejects (Mandatory Reason)
    UNDER_REVIEW --> ADDITIONAL_INFO_REQUIRED : Reviewer Requests Update
    
    ADDITIONAL_INFO_REQUIRED --> SUBMITTED : Candidate Re-submits Evidence
    
    AWAITING_CANDIDATE_INFO --> WAIVED : Authorized Waiver
    SUBMITTED --> WAIVED : Authorized Waiver
    UNDER_REVIEW --> WAIVED : Authorized Waiver
    ADDITIONAL_INFO_REQUIRED --> WAIVED : Authorized Waiver
    
    VERIFIED --> [*]
    FAILED --> [*]
    WAIVED --> [*]
    CANCELLED --> [*]
```

## 2. State Descriptions & Transitions

### 2.1 Initial States
- **`AWAITING_CANDIDATE_INFO`**: Default for cases where `evidenceRequired == true`. The prerequisite appears on the candidate's onboarding checklist awaiting document upload.
- **`NOT_STARTED`**: Default for cases where `evidenceRequired == false` (e.g. internal recruiter reference calls).

### 2.2 In-Flight States
- **`SUBMITTED`**: Candidate has uploaded documentation or submitted disclosures. The recruiter receives notification that evidence is ready for review.
- **`UNDER_REVIEW`**: Recruiter is actively inspecting evidence.
- **`ADDITIONAL_INFO_REQUIRED`**: Reviewer determined evidence is deficient (e.g. blurry image, missing pages). The case re-opens for candidate upload and dispatches a high-priority alert.

### 2.3 Terminal Outcomes
- **`VERIFIED`**: Evidence verified and prerequisite satisfied. Counted towards final hiring readiness.
- **`FAILED`**: Case failed verification. Requires explicit mandatory `failureReason`. Blocks final hiring confirmation.
- **`WAIVED`**: Authorized exception granted by recruiter/admin with explicit `waiverReason`. Counts towards prerequisite satisfaction without silent status corruption.
- **`CANCELLED`**: Prerequisite decommissioned during workflow execution.

## 3. Concurrency & Re-submission Protections
- Once a case reaches `VERIFIED` or `WAIVED`, candidate re-submissions are blocked by the service layer.
- Status updates automatically recalculate workflow aggregate metrics and hiring readiness.

