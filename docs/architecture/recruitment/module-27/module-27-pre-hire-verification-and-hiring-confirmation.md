# Module 27 — Pre-Hire Verification, Onboarding Prerequisites & Final Hiring Confirmation

## 1. System Overview
Module 27 bridges the critical operational gap between candidate offer acceptance (Module 26) and employment onboarding. It provides an enterprise-grade compliance and verification workflow engine that validates identity, qualifications, right-to-work status, and employment history before authorizing final hiring confirmation.

## 2. Core Functional Pillars
1. **Offer Acceptance Precondition Verification**:
   - Ensures an eligible offer exists in `ACCEPTED` status for the target application and tenant before initiating onboarding.
2. **Pre-Hire Requirement Templates**:
   - Company-configurable prerequisite definitions categorized across Identity, Education, Employment, Work Authorization, References, and Disclosures.
3. **Workflow & Verification Case Management**:
   - Idempotent workflow generation with itemized verification cases per prerequisite.
4. **Candidate Evidence Submission**:
   - Secure candidate self-service portal for document uploads and structured disclosures linked to Module 19 document storage.
5. **Reviewer Evaluation & Waiver Engine**:
   - Role-authorized recruiter review actions: Verify, Fail (with mandatory reason), or Request Additional Information.
   - Explicit authorized waivers with audit attribution for legitimate compliance exceptions.
6. **Authoritative Hiring Readiness Evaluation**:
   - Server-side rule engine determining whether mandatory onboarding prerequisites have been satisfied.
7. **Final Hiring Confirmation & Module 14 Lifecycle Integration**:
   - Atomic state transition of `JobApplication` from `OFFER` to `HIRED` with durable confirmation record and downstream HRIS handoff status.
8. **Real-time Event Notifications & Candidate Communication**:
   - Triggered alerts and transactional email communications at all workflow stages.

## 3. High-Level Architecture Flow

```mermaid
flowchart TD
    A[Accepted Offer: Module 26] --> B[POST /workflows: Initiate Pre-Hire Workflow]
    B --> C[Generate Pre-Hire Cases from Templates]
    C --> D[Candidate Submits Verification Evidence]
    D --> E[Recruiter Reviews Case Evidence]
    E -->|Approved| F[Mark Case VERIFIED]
    E -->|Deficient| G[Request Additional Information / Re-upload]
    E -->|Exception| H[Waive Case with Authorized Reason]
    E -->|Failed| I[Mark Case FAILED with Reason]
    F --> J[Evaluate Readiness Rules]
    H --> J
    G --> D
    I --> K[Block Final Hiring Confirmation]
    J -->|Mandatory Checks Satisfied| L[POST /confirm-hiring]
    L --> M[Module 14 Lifecycle: Transition to HIRED]
    M --> N[Create FinalHiringConfirmation Record]
    N --> O[Dispatch Final Hiring Notifications]
```

## 4. Key Entities Summary
- `PreHireRequirementTemplate`: Reusable tenant/global prerequisite definitions.
- `PreHireWorkflow`: Per-application onboarding verification orchestration instance.
- `PreHireVerificationCase`: Individual prerequisite compliance check.
- `PreHireEvidenceSubmission`: Candidate-uploaded evidence linked to `ApplicationDocument`.
- `FinalHiringConfirmation`: Immutable confirmation record capturing final authorization, actor snapshot, and downstream handoff state.

