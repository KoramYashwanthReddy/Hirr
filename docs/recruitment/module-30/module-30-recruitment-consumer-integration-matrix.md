# Module 30 — Recruitment Consumer Integration Matrix

## 1. Event Consumer Mapping Matrix

| Event Type | Module Origin | Target Consumer | Consumer Name | Business Action Taken |
| :--- | :--- | :--- | :--- | :--- |
| `HIRING_DECISION_APPROVED` | Module 24 | Application Lifecycle | `hyrrapp-recruitment.application-lifecycle-projection` | Updates `JobApplication` status to `OFFER` |
| `JOB_OFFER_GENERATED` | Module 25 | Application Lifecycle | `hyrrapp-recruitment.application-lifecycle-projection` | Synchronizes application to `OFFER` stage |
| `JOB_OFFER_ACCEPTED` | Module 26 | Application Lifecycle | `hyrrapp-recruitment.application-lifecycle-projection` | Confirms candidate acceptance on application record |
| `JOB_OFFER_ACCEPTED` | Module 26 | Onboarding Prerequisite | `hyrrapp-recruitment.onboarding-prerequisite-stager` | Idempotently stages `PreHireWorkflow` prerequisite package |
| `JOB_OFFER_ACCEPTED` | Module 26 | Communication Trigger | `hyrrapp-recruitment.communication-trigger` | Triggers offer acceptance notification to recruiter |
| `JOB_OFFER_DELIVERED` | Module 26 | Communication Trigger | `hyrrapp-recruitment.communication-trigger` | Logs delivery confirmation in recruitment communication log |
| `JOB_OFFER_REJECTED` | Module 26 | Application Lifecycle | `hyrrapp-recruitment.application-lifecycle-projection` | Transitions application to `REJECTED` state |
| `FINAL_HIRING_CONFIRMED` | Module 27 | Application Lifecycle | `hyrrapp-recruitment.application-lifecycle-projection` | Transitions `JobApplication` to terminal `HIRED` state |
| `FINAL_HIRING_CONFIRMED` | Module 27 | Communication Trigger | `hyrrapp-recruitment.communication-trigger` | Sends formal welcome & onboarding package notification |
| `PRE_HIRE_VERIFICATION_INITIATED` | Module 27 | Communication Trigger | `hyrrapp-recruitment.communication-trigger` | Sends candidate evidence submission invitation |
| *All Recruitment Events* | Modules 14–28 | Audit Projection | `hyrrapp-recruitment.audit-projection` | Records audit stream timeline projection for compliance |

---

## 2. Integration Verification Evidence

Every integration in this matrix is verified by automated test cases in `RecruitmentEventConsumerIdempotencyTest.java`:
- `testApplicationLifecycleProjectionOfferAccepted`: Confirms `APPLIED` -> `OFFER` transition.
- `testApplicationLifecycleProjectionHired`: Confirms `OFFER` -> `HIRED` transition.
- `testOnboardingPrerequisiteConsumerStaging`: Confirms `PreHireWorkflow` staging on offer acceptance.
- `testAuditProjectionConsumerRecordsActivity`: Confirms auditable activity logging across all event types.
