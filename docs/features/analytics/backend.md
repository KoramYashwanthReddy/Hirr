# Analytics backend

## Implementation inventory

The core package contains **37 Java source files**. This inventory is generated from the current source tree and should be refreshed when ownership changes.

### Controllers

- `AnalyticsController.java`
- `CanonicalAnalyticsController.java`
- `ReportController.java`

### Service and use-case types

- `AnalyticsExportService.java`
- `AnalyticsService.java`
- `RecruitmentAnalyticsService.java`
- `ReportService.java`

### Persistence types

- `AnalyticsQueryRepository.java`

## Tests

5 test source files were found under the matching core test package.

Keep domain rules in services/use cases, request validation in DTOs, and authorization/tenant predicates at the service and data access boundary. Avoid cross-domain repository writes that bypass the owning domain.

## Source of truth

Review src/main/java/com/hyrrapp/modules/analytics/ alongside src/test/java/, the active application configuration, and the applicable database migration. This inventory does not guarantee that every listed class is active at runtime.

## Request-to-data flow

```mermaid
sequenceDiagram
    actor Caller
    participant Entry as AnalyticsController
    participant Guard as Validation and authorization
    participant UseCase as AnalyticsExportServiceImpl
    participant Store as AnalyticsQueryRepository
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

**Source path:** `src/main/java/com/hyrrapp/modules/analytics/`. Primary classes: `AnalyticsController`, `AnalyticsExportServiceImpl`, `AnalyticsQueryRepository`, and `AnalyticsQuery`.

### Handoffs

  - No direct outbound HTTP, event-publisher, or provider adapter match was found in this package; check neighboring domains for indirect calls.

Confirm the concrete method, transaction boundary, repository predicate, and event/provider behavior before changing implementation. Read and write paths can have different controllers and authorization policies.

## Recruitment analytics aggregation

Funnel totals, distinct candidates, status counts, and duration averages are computed by scoped PostgreSQL aggregates over the requested company, optional job, and date range. Operational aging, recruiter workload, stale offers, and overdue unevaluated interviews also use aggregate/count queries rather than hydrating every application, offer, or interview.

