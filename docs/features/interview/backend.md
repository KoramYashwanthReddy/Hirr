# Interview backend

## Implementation inventory

The core package contains **74 Java source files**. This inventory is generated from the current source tree and should be refreshed when ownership changes.

### Controllers

- `AdminInterviewController.java`
- `CandidateInterviewScheduleController.java`
- `InterviewController.java`
- `InterviewPlanningController.java`
- `InterviewSchedulingController.java`

### Service and use-case types

- `InterviewConflictDetectionService.java`
- `InterviewPlanService.java`
- `InterviewSchedulingService.java`
- `InterviewService.java`
- `InterviewTimezoneService.java`

### Persistence types

- `InterviewAssignmentRepository.java`
- `InterviewEvaluationDraftRepository.java`
- `InterviewEvaluationRepository.java`
- `InterviewNoteRepository.java`
- `InterviewPlanRepository.java`
- `InterviewPlanRoundRepository.java`
- `InterviewPrepChecklistRepository.java`
- `InterviewRepository.java`
- `InterviewStatusHistoryRepository.java`

## Tests

8 test source files were found under the matching core test package.

Keep domain rules in services/use cases, request validation in DTOs, and authorization/tenant predicates at the service and data access boundary. Avoid cross-domain repository writes that bypass the owning domain.

## Source of truth

Review src/main/java/com/hyrrapp/modules/interview/ alongside src/test/java/, the active application configuration, and the applicable database migration. This inventory does not guarantee that every listed class is active at runtime.

## Request-to-data flow

```mermaid
sequenceDiagram
    actor Caller
    participant Entry as InterviewSchedulingController
    participant Guard as Validation and authorization
    participant UseCase as InterviewSchedulingServiceImpl
    participant Store as InterviewRepository
    participant DB as Database/read model
    participant Hook as Optional integration boundary

    Caller->>Entry: Send feature command or query
    Entry->>Guard: Validate input, identity, role, tenant, and state
    Guard-->>Entry: Allow or reject
    Entry->>UseCase: Invoke domain operation
    UseCase->>Store: Load state and enforce ownership/version rules
    Store->>DB: Read or persist the operation
    DB-->>Store: Persisted result
    Store-->>UseCase: Domain state
    opt Hook is configured for this workflow
      UseCase->>Hook: Publish/call with correlation and idempotency context
      Hook-->>UseCase: Accepted, rejected, or retryable result
    end
    UseCase-->>Entry: Result or domain error
    Entry-->>Caller: Stable response DTO/status
```

**Source path:** `src/main/java/com/hyrrapp/modules/interview/`. Primary classes: `InterviewSchedulingController`, `InterviewSchedulingServiceImpl`, `InterviewRepository`, and `Interview`.

### Handoffs

  - `InterviewSchedulingServiceImpl.java`

Confirm the concrete method, transaction boundary, repository predicate, and event/provider behavior before changing implementation. Read and write paths can have different controllers and authorization policies.

