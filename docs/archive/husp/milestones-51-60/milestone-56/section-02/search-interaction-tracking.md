# Module 56 — Search Request and Interaction Tracking

## 1. Tracking Lifecycle & Workflow
Search interactions are captured at clear functional milestones without interfering with search performance or availability:

```mermaid
sequenceDiagram
    autonumber
    actor User as Recruiter / Candidate
    participant UI as Search UI (Vanilla JS)
    participant API as Unified Search Controller
    participant Engine as OpenSearch / Projection Engine
    participant Analytics as SearchAnalyticsService

    User->>UI: Submit Search Criteria
    UI->>API: POST /api/v1/search
    API->>Engine: Execute Query & Retrieval
    Engine-->>API: Return Search Results (e.g. 15 hits)
    API-->>UI: Return Search Response (HTTP 200)

    opt Non-Disruptive Interaction Tracking
        UI->>Analytics: POST /api/v1/search/analytics/event (SEARCH_PERFORMED)
        Analytics-->>UI: HTTP 200 (Non-blocking)
    end

    User->>UI: Selects 3rd Result Card
    opt Result Selection Tracking
        UI->>Analytics: POST /api/v1/search/analytics/event (SEARCH_RESULT_SELECTED)
        Analytics-->>UI: HTTP 200 (Non-blocking)
    end
```

---

## 2. Resilience and Non-Disruption Invariant
> [!IMPORTANT]
> **Core Architecture Invariant**:
> Search requests must **never** depend on the success of analytics recording.
> In `SearchAnalyticsService.recordInteraction(...)`, any database timeout, constraint violation, or serialization error is caught and logged at debug/warn level, returning cleanly without raising an exception to the caller.
> If the analytics table or database connection pool is under pressure, user search queries continue executing normally.

---

## 3. Duplicate Event Prevention
- Client interactions emit a single `SEARCH_PERFORMED` event per distinct search request execution.
- Retries triggered by transient network failures do not generate duplicate user search events.
- Repeated clicks on the same result card within a single view session are throttled by the frontend interaction handler.

