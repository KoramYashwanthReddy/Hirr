# Application backend

## Implementation inventory

The core package contains **104 Java source files**. This inventory is generated from the current source tree and should be refreshed when ownership changes.

### Controllers

- `AdminJobApplicationController.java`
- `ApplicationPipelineController.java`
- `ApplicationTransparencyController.java`
- `JobApplicationController.java`
- `RecruiterJobApplicationController.java`
- `RecruiterResponseCommitmentController.java`
- `RecruitmentPipelineController.java`

### Service and use-case types

- `ApplicationPipelineService.java`
- `ApplicationTransparencyService.java`
- `AtsService.java`
- `CandidateCollaborationService.java`
- `JobApplicationService.java`
- `RecruitmentPipelineService.java`

### Persistence types

- `ApplicationAssignmentHistoryRepository.java`
- `ApplicationCollaborationCommentRepository.java`
- `ApplicationFollowupTaskRepository.java`
- `ApplicationResponseCommitmentRepository.java`
- `ApplicationStatusHistoryRepository.java`
- `CandidateEvaluationRepository.java`
- `JobApplicationRepository.java`
- `JobApplicationSubmissionLedgerRepository.java`
- `RecruitmentStageRepository.java`

## Tests

20 test source files were found under the matching core test package.

Keep domain rules in services/use cases, request validation in DTOs, and authorization/tenant predicates at the service and data access boundary. Avoid cross-domain repository writes that bypass the owning domain.

## Source of truth

Review src/main/java/com/hyrrapp/modules/application/ alongside src/test/java/, the active application configuration, and the applicable database migration. This inventory does not guarantee that every listed class is active at runtime.

## Request-to-data flow

```mermaid
sequenceDiagram
    actor Caller
    participant Entry as JobApplicationController
    participant Guard as Validation and authorization
    participant UseCase as JobApplicationServiceImpl
    participant Store as JobApplicationRepository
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

**Source path:** `src/main/java/com/hyrrapp/modules/application/`. Primary classes: `JobApplicationController`, `JobApplicationServiceImpl`, `JobApplicationRepository`, and `JobApplication`.

### Handoffs

  - No direct outbound HTTP, event-publisher, or provider adapter match was found in this package; check neighboring domains for indirect calls.

Confirm the concrete method, transaction boundary, repository predicate, and event/provider behavior before changing implementation. Read and write paths can have different controllers and authorization policies.

## Pipeline board paging

`GET /api/recruiter/pipeline/board` accepts optional `page` (zero-based, default `0`) and `size` (default `50`, capped at `100`). The response includes page metadata, the page's candidate cards, full filtered `totalApplications`, and full status counts in each column. The recruiter workspace loads additional pages on demand. Authorization is checked on each returned application page.

