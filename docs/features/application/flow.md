# Application flow

## Purpose and scope

This guide presents the feature flow in plain language and as a visual sequence. It follows the representative source path in [overview](overview.md) and [backend](backend.md). Alternate controllers may expose operations with different rules.

## Flow in plain language

1. Candidate chooses a job and starts an application.
2. The application endpoint validates the candidate, posting, required answers, and duplicate-submission rules.
3. The application service persists the application and initializes pipeline/history where configured.
4. The client receives the saved state and can follow later status changes.

The candidate apply modal uploads or selects a resume, collects configured form answers, and posts to `/api/jobs/{jobId}/applications` with an idempotency key stable across retries of the same submission. The applications workspace reads the candidate-scoped `/api/applications` page and loads details or withdraws through the corresponding application routes.

For the recruiter board, the client requests a filtered page from `GET /api/recruiter/pipeline/board`; it loads more pages using the returned `hasNext` and page metadata. The server scopes the query to the authorized company or job and computes full stage counts in the database.

### Source handoffs

1. **Start:** `frontend/app/user/applications/applications.js` leads into `JobApplicationController`.
2. **Rules:** `JobApplicationController` delegates business decisions to `JobApplicationServiceImpl`.
3. **Data:** the service reads or updates `JobApplicationRepository`; transaction and ownership rules are enforced by the implementation.
4. **Return:** the endpoint maps the domain outcome to a response. Validation and authorization errors stop before protected changes.
5. **Optional work:** integrations and events run only where configured; asynchronous operations must expose durable status.

### UI entry points

- `frontend/app/user/applications/applications.js`
- `frontend/app/user/applications/index.html`
- `frontend/app/user/applications/applications.html`
- `frontend/app/user/applications/applications.css`
- `frontend/app/user/applications/applications.api.js`
- `frontend/app/user/applications/application-detail.js`

### Backend entry points

- `AdminJobApplicationController.java`
- `ApplicationPipelineController.java`
- `ApplicationTransparencyController.java`
- `JobApplicationController.java`
- `RecruiterJobApplicationController.java`
- `RecruiterResponseCommitmentController.java`
- `RecruitmentPipelineController.java`

### Provider and event hooks

No direct provider/event hook was identified in the feature overview inventory.

## Visual flow

This diagram follows the same action as the numbered walkthrough. Optional work is conditional on configuration; the error branch returns a safe failure response.

```mermaid
sequenceDiagram
    actor Caller as User or triggering process
    participant UI as Feature UI or API client
    participant Client as Feature request client
    participant Entry as JobApplicationController
    participant Guard as Validation and access policy
    participant Logic as JobApplicationServiceImpl
    participant Store as JobApplicationRepository
    participant DB as Database or read model
    participant Hook as Optional configured integration/event

    Caller->>UI: Start feature action
    UI->>Client: Submit command or query
    Client->>Entry: Send request with identity/correlation context
    Entry->>Guard: Validate input, identity, tenant, permission, and state
    alt Invalid request or denied caller
        Guard-->>Entry: Reject before protected operation
        Entry-->>Client: Safe error response
        Client-->>UI: Show validation/access outcome
    else Request is accepted
        Guard-->>Entry: Allow operation
        Entry->>Logic: Invoke feature rule
        Logic->>Store: Read or persist feature state
        Store->>DB: Execute repository operation
        DB-->>Store: Persisted state or conflict
        Store-->>Logic: Return domain records
        opt Side effect configured for this operation
            Logic->>Hook: Dispatch provider/event with correlation
            Hook-->>Logic: Accepted, failed, or retryable outcome
        end
        Logic-->>Entry: Domain result and durable status
        Entry-->>Client: Response DTO or operation status
        Client-->>UI: Render result and next permitted action
    end
```

## Failure and recovery

- Invalid input, missing identity, authorization failure, or tenant mismatch returns a safe error before protected state changes.
- Concurrent updates and duplicate submissions follow feature-specific version/idempotency rules; re-read state before retrying.
- Optional provider/event failures remain pending or failed when asynchronous and follow the owning integration retry/reconciliation policy.
- Use the request/correlation ID to trace UI, API, persistence, and provider work. Do not log credentials or sensitive payloads.

## Related documentation

- [Feature overview](overview.md)
- [Backend implementation and endpoint inventory](backend.md)
- [UI entry points](ui.md)
- [Contracts, security, and data](contracts-security-data.md)
- [Improvements and delivery plan](improvements.md)
