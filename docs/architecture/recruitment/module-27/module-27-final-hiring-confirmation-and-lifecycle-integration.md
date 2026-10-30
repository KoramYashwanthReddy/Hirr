# Module 27 — Final Hiring Confirmation & Lifecycle Integration

## 1. Overview
Final Hiring Confirmation is the authoritative transition point where recruitment completes and the candidate formally becomes an employee. This action is executed via `POST /api/v1/recruitment/pre-hire/workflows/{id}/confirm-hiring`.

## 2. Pre-Execution Validation Gates
Before executing final confirmation, the service rigorously checks:
1. **Recruiter Authorization**: Authenticated user must possess recruiter/admin role and active company membership.
2. **Server-Side Readiness Check**: `evaluateReadiness()` is called authoritatively on the backend. Client-side flags are completely ignored.
3. **Offer Acceptance Invariant**: Verifies `jobOfferRepository.findById(workflow.getOfferId())` is still in `OfferStatus.ACCEPTED`. If rescinded, expired, or renegotiated, confirmation is blocked.
4. **Idempotency Gate**: Replays with the same `idempotencyKey` or requests for already-confirmed workflows immediately return the existing `FinalHiringConfirmationDto` without creating duplicate records or repeating state transitions.

## 3. Module 14 Lifecycle State Transition
Once validated, the service calls the authoritative `ApplicationLifecycleEngine`:
```java
applicationLifecycleEngine.executeTransition(
    ApplicationTransitionCommand.builder()
        .applicationId(workflow.getApplicationId())
        .targetStatus(ApplicationStatus.HIRED)
        .reason("Pre-hire verification prerequisites satisfied. Final hiring confirmed.")
        .notes("Workflow ID: " + workflow.getId() + ", Offer ID: " + workflow.getOfferId())
        .actorEmail(recruiter.getEmail())
        .actorRole(resolveActorRoleName(recruiter, companyId))
        .build()
);
```

## 4. Post-Confirmation Side Effects
1. **Durable Confirmation Persistence**:
   - Saves `FinalHiringConfirmation` with actor user ID, name, timestamp, and `downstreamHandoffStatus = "COMPLETED"`.
2. **Workflow Closure**:
   - Updates `PreHireWorkflow`: `status = CONFIRMED`, `completedAt = now()`, `confirmedAt = now()`, `confirmedByUserId = recruiterId`.
3. **Candidate Communication**:
   - Dispatches in-app notification: `FINAL_HIRING_CONFIRMED`.
   - Sends transactional welcome email: `FINAL_HIRING_CONFIRMED`.

