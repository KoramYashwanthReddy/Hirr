# End-to-end application flow

This guide connects the main user journeys across the UI, core backend, service reactor, data store, and external systems. Route ownership varies by deployment; confirm the active gateway and service configuration before treating a conceptual path as the production path.

## Candidate journey: account to application

```mermaid
sequenceDiagram
    actor Candidate
    participant UI as User workspace
    participant Auth as AuthController / AuthServiceImpl
    participant Profile as Candidate profile APIs
    participant Search as Job search APIs
    participant Jobs as JobApplicationController
    participant Pipeline as RecruitmentPipelineService
    participant DB as PostgreSQL
    participant Notify as Notification/event boundary

    Candidate->>UI: Register, verify, and sign in
    UI->>Auth: Submit credentials or OAuth callback
    Auth->>DB: Create/load user, validate account, issue JWT
    Auth-->>UI: Auth response and user context
    Candidate->>UI: Complete profile and upload resume
    UI->>Profile: Save profile, skills, and resume metadata
    Profile->>DB: Validate ownership and persist profile/document records
    Candidate->>UI: Search jobs and open a posting
    UI->>Search: Search with filters and visibility context
    Search->>DB: Apply publication, tenant, and access filters
    Search-->>UI: Results and job details
    Candidate->>UI: Submit application
    UI->>Jobs: Submit application and supporting data
    Jobs->>DB: Validate job/candidate, deduplicate, persist application
    Jobs->>Pipeline: Initialize application stage and history
    Pipeline->>DB: Persist stage/history records
    Jobs-->>UI: Application state and next actions
    Jobs-->>Notify: Publish/dispatch configured application notification
```

The UI/API request includes the authenticated identity; candidate and company IDs supplied by the browser must be checked against server-side ownership. Resume files are stored through the configured document storage path; the database stores metadata and references.

## Employer journey: company to published job

```mermaid
sequenceDiagram
    actor Employer
    participant UI as Company owner/admin workspace
    participant Company as Company registration and verification APIs
    participant DB as PostgreSQL
    participant Jobs as Job management APIs
    participant Review as Moderation / verification rules
    participant Search as Search/index boundary
    participant Notify as Notification boundary

    Employer->>UI: Register organization and submit verification details
    UI->>Company: Create company and upload evidence
    Company->>DB: Persist tenant, membership, and verification case
    Company-->>UI: Verification state and required actions
    Employer->>UI: Create job and configure screening/form fields
    UI->>Jobs: Submit draft job for validation
    Jobs->>DB: Validate tenant ownership and persist draft
    Employer->>UI: Submit job for review or publish when permitted
    UI->>Review: Request moderation/eligibility decision
    Review->>DB: Persist decision and audit trail
    Review-->>Jobs: Approved/rejected status
    Jobs->>DB: Transition job state and publication metadata
    Jobs-->>Search: Trigger indexing/syndication where configured
    Jobs-->>Notify: Notify relevant employer/candidate audiences
    Jobs-->>UI: Return resulting job state
```

The verification and moderation paths may be asynchronous. The UI must display the persisted state and not assume that submission means approval or publication.

## Recruiter journey: review, interview, and decision

1. Recruiter opens the tenant-scoped application pipeline.
2. Backend checks recruiter membership and job/company scope before returning applications.
3. Recruiter reviews the application, documents, evaluation data, and permitted candidate details.
4. Stage transitions are validated against the configured pipeline and written with status history.
5. Interview scheduling validates participants, time zone, availability, and calendar integration configuration.
6. Interview events and notifications are emitted through configured boundaries; provider failure must not silently lose the business state.
7. Recruiter records the decision or offer outcome; the candidate timeline and application state are updated.

The backend domains involved include `application`, `interview`, `candidate`, `notification`, `calendar`, and, where enabled, `integration` and `billing`.

## Billing journey: entitlement-backed operation

1. A customer reads the public plan catalog.
2. The UI starts checkout through the billing API.
3. The server creates a provider order using server-side credentials and records the pending transaction.
4. The provider sends a signed webhook; the backend validates signature, timestamp, and event idempotency.
5. The billing ledger/subscription state is committed once, then entitlements and usage limits are recalculated.
6. The UI reads the resulting subscription and entitlement state from the server.

Never grant an entitlement from a browser redirect alone. Treat the verified provider event and persisted transaction state as authoritative.

## Shared request lifecycle

```mermaid
flowchart LR
    UI[Workspace action] --> Client[Shared API client or workspace wrapper]
    Client --> Auth[JWT and correlation context]
    Auth --> Edge[Configured gateway / ingress]
    Edge --> Route[Owning controller]
    Route --> Policy[Validation, authorization, tenant check]
    Policy --> UseCase[Domain service]
    UseCase --> Store[(Repository / database)]
    UseCase --> SideEffect[Outbox, event, provider, or notification]
    Store --> Map[Response DTO]
    SideEffect --> Map
    Map --> Client
    Client --> UI
```

## Failure and retry behavior

- Validation or permission failure returns a stable client error and performs no mutation.
- A tenant mismatch is denied without revealing whether another tenant's record exists.
- A retryable write uses an idempotency key, unique event ID, or expected-state/version condition.
- An external provider timeout is recorded and retried within a bounded policy; reconciliation resolves uncertain outcomes.
- A notification failure does not roll back an already committed business transition unless the operation is explicitly transactional with that provider.
- Correlation IDs connect browser, gateway, backend, event, and provider diagnostics without logging secrets or unnecessary personal data.
