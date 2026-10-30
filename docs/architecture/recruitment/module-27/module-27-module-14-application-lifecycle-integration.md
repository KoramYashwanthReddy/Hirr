# Module 27 — Module 14 Application Lifecycle Integration Report

## 1. Overview
HirrApp enforces a single source of truth for job application status transitions via **Module 14 (`ApplicationLifecycleEngine`)**. Module 27 does not modify application statuses directly via SQL or repository save calls; instead, it delegates state progression to the lifecycle engine.

## 2. Transition Matrix Alignment
- **Canonical Transition**: `ApplicationStatus.OFFER` -> `ApplicationStatus.HIRED`.
- In `ApplicationLifecycleEngine.ALLOWED_TRANSITIONS`, `OFFER` allows transitions to `HIRED`, `REJECTED`, and `WITHDRAWN`.
- `HIRED` is a terminal state with an empty outgoing transition set (`Set.of()`).

## 3. Invocation Mechanics
When `confirmFinalHiring()` completes verification, it constructs an `ApplicationTransitionCommand`:
```java
ApplicationTransitionCommand command = ApplicationTransitionCommand.builder()
    .applicationId(workflow.getApplicationId())
    .targetStatus(ApplicationStatus.HIRED)
    .reason("Pre-hire verification prerequisites satisfied. Final hiring confirmed.")
    .notes("Workflow ID: " + workflow.getId() + ", Offer ID: " + workflow.getOfferId())
    .actorEmail(recruiter.getEmail())
    .actorRole(resolveActorRoleName(recruiter, companyId))
    .build();

applicationLifecycleEngine.executeTransition(command);
```

## 4. Idempotency & Audit Recording
- **Idempotency**: If the application is already in `HIRED` status (e.g. from a network retry), the lifecycle engine logs the short-circuit and returns the application response cleanly without throwing an exception or inserting redundant audit rows.
- **Durable Audit**: The lifecycle engine automatically records the status transition in the recruitment state audit log with actor attribution, timestamp, and transition rationale.

