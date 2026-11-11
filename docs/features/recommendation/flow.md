# Recommendation flow

## Purpose and scope

This guide presents the feature flow in plain language and as a visual sequence. It follows the representative source path in [overview](overview.md) and [backend](backend.md). Alternate controllers may expose operations with different rules.

## Flow in plain language

1. The user opens a recommendation surface or an authorized caller requests ranked results.
2. The API resolves user context and validates requested scope and filters.
3. The ranking service combines eligible signals/preferences and records submitted feedback.
4. The UI displays permitted results/explanations; feedback can inform later rankings.

### Source handoffs

1. **Start:** `frontend/app/user/dashboard/candidate-recommendations.js` leads into `RecommendationRankingController`.
2. **Rules:** `RecommendationRankingController` delegates business decisions to `RecommendationQualityAnalyticsServiceImpl`.
3. **Data:** the service reads or updates `RecommendationMetricSnapshotRepository`; transaction and ownership rules are enforced by the implementation.
4. **Return:** the endpoint maps the domain outcome to a response. Validation and authorization errors stop before protected changes.
5. **Optional work:** integrations and events run only where configured; asynchronous operations must expose durable status.

### UI entry points

- `frontend/app/user/dashboard/candidate-recommendations.js`
- `frontend/app/user/profile/recommendation-modal/recommendation-modal.js`
- `frontend/app/user/profile/recommendation-modal/recommendation-modal.html`
- `frontend/app/user/profile/recommendation-modal/recommendation-modal.css`
- `frontend/app/user/profile/recommendation-modal/recommendation-modal.api.js`

### Backend entry points

- `CandidateDiscoveryController.java`
- `CandidateJobMatchingController.java`
- `CandidateNextActionController.java`
- `CareerIntelligenceController.java`
- `HiringActionRecommendationController.java`
- `InterviewPrepRecommendationController.java`
- `RecommendationAnalyticsController.java`
- `RecommendationCacheOperationsController.java`
- `RecommendationConfigController.java`
- `RecommendationDiversityController.java`
- `RecommendationEventOperationsController.java`
- `RecommendationExperimentController.java`
- `RecommendationExplainabilityController.java`
- `RecommendationFeedbackController.java`
- `RecommendationFeedController.java`

### Provider and event hooks

- `RecommendationFeedbackServiceImpl.java`

## Visual flow

This diagram follows the same action as the numbered walkthrough. Optional work is conditional on configuration; the error branch returns a safe failure response.

```mermaid
sequenceDiagram
    actor Caller as User or triggering process
    participant UI as Feature UI or API client
    participant Client as Feature request client
    participant Entry as RecommendationRankingController
    participant Guard as Validation and access policy
    participant Logic as RecommendationQualityAnalyticsServiceImpl
    participant Store as RecommendationMetricSnapshotRepository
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
