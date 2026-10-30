# Module 24 — Application Lifecycle Integration

## 1. Single-Writer Lifecycle Boundary

A fundamental principle of HirrApp's architecture is that **Module 14 (`ApplicationLifecycleEngine`) is the sole authoritative owner of candidate application state transitions**.

Module 24 strictly abides by this rule:
- It **never** executes direct updates like `application.setStatus(OFFER)` or arbitrary SQL mutations.
- All candidate stage movements are dispatched through `applicationLifecycleEngine.executeTransition(ApplicationTransitionCommand)`.

---

## 2. Command Encapsulation & Preconditions

When a hiring decision is approved (or rejected as a final outcome), Module 24 constructs an `ApplicationTransitionCommand`:

```java
ApplicationTransitionCommand command = ApplicationTransitionCommand.builder()
        .applicationId(application.getId())
        .targetStatus(targetStatus)
        .reason("Hiring decision executed: " + decision + (rationale != null ? " (" + rationale + ")" : ""))
        .notes("Authorized by " + actor.getEmail() + " (Decision ID #" + decisionId + ")")
        .actorEmail(actor.getEmail())
        .actorRole(actorRole)
        .build();

applicationLifecycleEngine.executeTransition(command);
```

### 2.1 State Matrix Alignment

Module 14 verifies that the transition is valid according to the canonical matrix:
- `INTERVIEW` $\rightarrow$ `OFFER`: Permitted.
- `SHORTLISTED` $\rightarrow$ `OFFER`: Permitted.
- `INTERVIEW` $\rightarrow$ `REJECTED`: Permitted.
- `HIRED` / `REJECTED` / `WITHDRAWN` $\rightarrow$ Any: Blocked as immutable terminal states.

### 2.2 Transactional Rollback Guarantee

The entire operation executes inside a single Spring `@Transactional` context:
1. `hiring_decisions` status updated to `APPROVED`.
2. Action recorded in `hiring_decision_actions`.
3. `applicationLifecycleEngine.executeTransition()` invoked.
   - Module 14 verifies invariants.
   - Updates `job_applications.status = OFFER`.
   - Records `application_status_history`.
   - Emits transactional outbox event.
4. If Module 14 rejects the transition (e.g. invalid transition or optimistic lock mismatch), an exception is thrown, rolling back the database transaction completely.
5. This prevents any inconsistency where a decision appears approved but the application failed to advance.

