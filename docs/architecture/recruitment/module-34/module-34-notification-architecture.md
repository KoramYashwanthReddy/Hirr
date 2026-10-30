# Module 34 — Recruitment Notification Architecture

## 1. Architectural Blueprint
The recruitment notification subsystem decouples business events from external communication delivery, ensuring high availability, multi-tenant isolation, preference enforcement, and fault tolerance.

```mermaid
flowchart TD
    A[Domain Events: Offers, Interviews, Pre-hire] -->|Transactional Outbox| B(RecruitmentConsumerCoordinator)
    B -->|Route Event| C[RecruitmentNotificationConsumer]
    C -->|Dispatch Request| D[RecruitmentNotificationService]
    D -->|Check Eligibility & Preferences| E{Is Eligible / Mandatory?}
    E -- No --> F[Skip Delivery]
    E -- Yes --> G[Persist RecruitmentNotificationDelivery]
    G --> H[In-App Notification Dispatch]
    G --> I[Email Dispatch Service]
    I -->|Transient Failure| J[Enqueue BackgroundJob: RECRUITMENT_NOTIFICATION_DISPATCH]
    J --> K[BackgroundJobOrchestrationEngine]
    K -->|Claim & Retry| L[RecruitmentNotificationDispatchJobHandler]
    L -->|Success| M[Mark Delivery DELIVERED]
    L -->|Exhausted| N[Transition to DEAD_LETTER]
```

## 2. Core Components
- **`RecruitmentNotificationConsumer`:** Listens to canonical domain events (`JOB_OFFER_DELIVERED`, `INTERVIEW_CREATED`, `PRE_HIRE_VERIFICATION_INITIATED`, `FINAL_HIRING_CONFIRMED`).
- **`RecruitmentNotificationService` & `RecruitmentNotificationServiceImpl`:** Orchestrates channel eligibility, mandatory overrides, delivery persistence, and fallback queuing.
- **`RecruitmentNotificationDelivery`:** Entity recording each notification attempt, delivery reference, provider message IDs, attempt counts, and error classifications.
- **`BackgroundJobOrchestrationEngine`:** Coordinates durable background tasks without blocking web request threads.

