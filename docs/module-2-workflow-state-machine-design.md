# Module 2 — Verification Workflow State Machine Design

## 1. Executive Summary & Purpose
The **HirrApp Company Verification State Machine** is the authoritative, deterministic workflow engine governing how employer entities progress from initial registration to fully verified, active corporate participants on the platform. It prevents arbitrary status mutations, enforces DAG (Directed Acyclic Graph) prerequisite satisfaction, guarantees tenant isolation, prevents anti-self-approval, and preserves audit trails across all state mutations.

## 2. Core Architectural Principles
1. **Explicit Level Separation**:
   - **Company Lifecycle Status**: (`ONBOARDING`, `PENDING_VERIFICATION`, `VERIFIED`, `REJECTED`, `SUSPENDED`)
   - **Case Status**: (`NOT_STARTED`, `IN_PROGRESS`, `UNDER_REVIEW`, `ACTION_REQUIRED`, `APPROVED`, `REJECTED`, `CANCELLED`)
   - **Stage Status**: (`NOT_STARTED`, `IN_PROGRESS`, `READY_FOR_SUBMISSION`, `SUBMITTED`, `UNDER_REVIEW`, `ACTION_REQUIRED`, `COMPLETED`, `REJECTED`, `NOT_APPLICABLE`, `CANCELLED`)
   *Crucial Rule*: Company-level, case-level, and stage-level statuses are never conflated into ambiguous fields.

2. **Server-Side Authoritative Progression**:
   - The frontend never dictates whether a prerequisite is met or whether a stage is completed.
   - Status changes only occur through centralized backend service invocations:
     [VerificationStateMachineService](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/service/VerificationStateMachineService.java)
     [VerificationStateMachineServiceImpl](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/service/impl/VerificationStateMachineServiceImpl.java)

3. **Multi-Tenant Company Membership Verification**:
   - Any company user attempting to read or modify workflow state must have verified membership in that company via [CompanyMemberRepository](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/repository/CompanyMemberRepository.java).
   - Cross-tenant access is rejected with `AccessDeniedException` (HTTP 403).

4. **Anti-Self-Approval Enforcement**:
   - A reviewer who is also a registered member or owner of the target company is strictly blocked from making adjudication decisions on their own company case.

5. **Terminal Stage Gating**:
   - The final stage (`DECISION_ACTIVATION`) cannot be initiated or completed until **all** prior applicable mandatory stages are in `COMPLETED` or `NOT_APPLICABLE` state.

## 3. High-Level State Transition Diagram

```mermaid
stateDiagram-v2
    [*] --> NOT_STARTED: Case Initialized
    NOT_STARTED --> IN_PROGRESS: startStage() [Prerequisites Satisfied]
    IN_PROGRESS --> IN_PROGRESS: saveStageData() [Draft State Saved]
    IN_PROGRESS --> READY_FOR_SUBMISSION: All Required Fields Validated
    READY_FOR_SUBMISSION --> SUBMITTED: submitStage() [Company User]
    SUBMITTED --> UNDER_REVIEW: Reviewer Claims / Begins Adjudication
    UNDER_REVIEW --> ACTION_REQUIRED: Reviewer Requests Corrections
    ACTION_REQUIRED --> IN_PROGRESS: Company Owner Edits Data
    UNDER_REVIEW --> COMPLETED: Reviewer Approves Stage
    UNDER_REVIEW --> REJECTED: Reviewer Rejects Stage
    COMPLETED --> IN_PROGRESS: Authorized Reopen with Audit Reason
```

## 4. Key Services and Classes
- **Service Interface**: [VerificationStateMachineService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/service/VerificationStateMachineService.java)
- **Service Implementation**: [VerificationStateMachineServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/service/impl/VerificationStateMachineServiceImpl.java)
- **Case Entity**: [CompanyVerificationCase.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/entity/CompanyVerificationCase.java)
- **Stage Execution Entity**: [VerificationStage.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/entity/VerificationStage.java)
