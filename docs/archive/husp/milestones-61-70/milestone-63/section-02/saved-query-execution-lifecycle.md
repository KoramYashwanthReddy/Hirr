# HirrApp Unified Search Platform (HUSP) — Module 63
## Saved Query Execution Lifecycle and Telemetry

### 1. Lifecycle Overview
Executing a saved query is not merely replaying a stored string; it is a secured, multi-step lifecycle that performs authorization verification, dynamic schema revalidation, audit telemetry tracking, and seamless delegation to the search engine.

```mermaid
sequenceDiagram
    autonumber
    actor User as Authenticated Caller
    participant API as QueryBuilderController
    participant SQS as SavedSearchQueryService
    participant VAL as QueryBuilderCompilerAndValidator
    participant REPO as SavedSearchQueryRepository
    participant SEARCH as UnifiedSearchService
    participant OS as OpenSearch Cluster

    User->>API: POST /api/v1/search/saved-queries/{id}/execute
    API->>SQS: executeSavedQuery(id, tenantId, userId, userRole, page, size)
    SQS->>REPO: findByIdAndTenantId(id, tenantId)
    REPO-->>SQS: SavedSearchQuery entity
    SQS->>SQS: verifyAccess(entity, userId)
    SQS->>VAL: revalidate(entity.queryDefinitionJson, userRole)
    Note over SQS,VAL: Crucial Step: Prevents privilege escalation
    VAL-->>SQS: Validated AST / Query
    SQS->>REPO: incrementExecutionCount(id, now())
    SQS->>SEARCH: search(domain, compiledBooleanQuery, tenantId, page, size)
    SEARCH->>OS: Execute Boolean Query DSL
    OS-->>SEARCH: SearchHits
    SEARCH-->>API: UnifiedSearchResult
    API-->>User: 200 OK (UnifiedSearchResult)
```

### 2. Execution-Time Security Revalidation (The "Stale Permission Invariant")
A critical vulnerability in enterprise search systems occurs when a saved query is created by a privileged user (e.g. a Recruiter searching for candidate salary expectations) and shared with the organization. If an unprivileged user (e.g. Candidate or Interviewer) executes that saved query, standard implementations might execute the query without checking if the current caller is allowed to query those fields.

**HUSP Module 63 Remediates This Invariant**:
During `executeSavedQuery`, the server parses `query_definition_json` and runs `QueryBuilderCompilerAndValidator.validate(...)` using the **executing caller's current role**:
```java
ConditionGroupDto rootGroup = objectMapper.readValue(query.getQueryDefinitionJson(), ConditionGroupDto.class);
QueryBuilderPreviewDto validation = compilerAndValidator.validateAndPreview(
    new StructuredQueryBuilderRequest(query.getDomain(), rootGroup),
    callerUserRole
);

if (!validation.isValid()) {
    throw new QueryBuilderValidationException(
        "Saved query failed execution-time authorization revalidation: " +
        String.join(", ", validation.getValidationMessages())
    );
}
```
If a non-recruiter executes a query referencing `salaryExpectation`, the request fails with `400 Bad Request` prior to executing any OpenSearch query.

### 3. Execution Telemetry & Counters
Every successful execution atomically updates telemetry:
- `execution_count`: Incremented by 1.
- `last_executed_at`: Set to `Instant.now()`.
This telemetry enables administrators to identify popular search patterns, identify orphaned or unused queries for archival, and prioritize search index caching.

