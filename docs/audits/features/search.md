# Job, candidate and platform search audit

**Capability:** `search`  
**Static status:** source/UI/test inventory captured; production behavior **UNVERIFIED**.  
**Core source path:** `src/main/java/com/hyrrapp/modules/search/`  
**Feature documentation:** [Overview](../../features/search/overview.md) | [Flow](../../features/search/flow.md) | [Backend](../../features/search/backend.md) | [UI](../../features/search/ui.md) | [Contracts/security/data](../../features/search/contracts-security-data.md)

## Current state and evidence

`src/main/java/com/hyrrapp/modules/search/` contains **157 Java files**. Source presence is not runtime activation. Matching local core test files: **23**. Counts are files, not test methods, passing checks, or runtime routes.

The current diagram is the feature guide's documented flow. Treat it as a hypothesis to check against the actual controller, service, repository, frontend caller, tests, and enabled deployment profile.

## Current documented flow

**Primary user action:** User query returns authorized matching records.

````mermaid
sequenceDiagram
    actor Caller as User or triggering process
    participant UI as Feature UI or API client
    participant Client as Feature request client
    participant Entry as JobSearchController
    participant Guard as Validation and access policy
    participant Logic as JobSearchServiceImpl
    participant Store as JobPostingRepository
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
````

### UI paths listed by the feature guide

- `frontend/app/user/search/search.js`
- `frontend/app/superadmin/search-governance/search-governance.js`
- `frontend/app/superadmin/search-governance/search-governance.css`
- `frontend/app/superadmin/search-governance/search-governance.api.js`
- `frontend/app/superadmin/search-governance/index.html`
- `frontend/app/user/search/search.html`

### Local core test source files

- `src/test/java/com/hyrrapp/modules/search/abuse/SearchAbuseProtectionMonitoringTest.java`
- `src/test/java/com/hyrrapp/modules/search/controller/ApplicationSearchControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/search/controller/InterviewSearchControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/search/controller/JobSearchControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/search/export/SearchExportDocumentGeneratorTest.java`
- `src/test/java/com/hyrrapp/modules/search/export/SearchExportServiceTest.java`
- `src/test/java/com/hyrrapp/modules/search/freshness/SearchIndexFreshnessMonitoringTest.java`
- `src/test/java/com/hyrrapp/modules/search/highlight/SearchHighlightServiceTest.java`
- `src/test/java/com/hyrrapp/modules/search/history/SearchHistoryServiceTest.java`
- `src/test/java/com/hyrrapp/modules/search/JobDiscoverySearchAndFilterIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/search/performance/SearchPerformanceProfilingTest.java`
- `src/test/java/com/hyrrapp/modules/search/personalization/PersonalizedSearchPreferencesTest.java`
- `src/test/java/com/hyrrapp/modules/search/quality/SearchQualityMonitoringTest.java`
- `src/test/java/com/hyrrapp/modules/search/ranking/experiment/SearchRankingExperimentationTest.java`
- `src/test/java/com/hyrrapp/modules/search/ranking/explain/SearchRankingExplainabilityTest.java`
- `src/test/java/com/hyrrapp/modules/search/saved/SavedSearchServiceTest.java`
- `src/test/java/com/hyrrapp/modules/search/service/ApplicationSearchServiceTest.java`
- `src/test/java/com/hyrrapp/modules/search/service/InterviewSearchServiceTest.java`
- `src/test/java/com/hyrrapp/modules/search/service/JobSearchServiceTest.java`
- `src/test/java/com/hyrrapp/modules/search/suggestion/SearchSuggestionServiceTest.java`
- `src/test/java/com/hyrrapp/modules/search/template/SearchTemplateServiceTest.java`
- `src/test/java/com/hyrrapp/modules/search/workspace/SearchWorkspaceServiceTest.java`
- `src/test/java/com/hyrrapp/modules/search/zeroresult/SearchZeroResultRecoveryTest.java`

### Filename-matched frontend test source files

- `frontend/tests/job-discovery-search.test.mjs`
- `frontend/tests/module34-search-frontend-navigation.test.mjs`
- `frontend/tests/module35-search-state-management.test.mjs`
- `frontend/tests/module36-search-accessibility-responsive.test.mjs`
- `frontend/tests/module38-candidate-search-ux.test.mjs`
- `frontend/tests/module39-recruiter-search-ux.test.mjs`
- `frontend/tests/module40-admin-owner-interviewer-search-ux.test.mjs`
- `frontend/tests/module41-search-governance-admin.test.mjs`
- `frontend/tests/module42-cross-role-search-verification.test.mjs`
- `frontend/tests/module63-search-query-builder.test.mjs`
- `frontend/tests/module64-context-aware-search.test.mjs`
- `frontend/tests/module71-personalized-search-preferences.test.mjs`
- `frontend/tests/module72-saved-searches-alerts.test.mjs`
- `frontend/tests/module73-search-history-templates.test.mjs`
- `frontend/tests/module74-search-export-reports.test.mjs`
- `frontend/tests/module75-search-workspace.test.mjs`
- `frontend/tests/module76-search-suggestions.test.mjs`
- `frontend/tests/module77-search-highlighting.test.mjs`
- `frontend/tests/module79-search-interaction.test.mjs`
- `frontend/tests/module81-search-performance.test.mjs`
- `frontend/tests/module82-search-quality.test.mjs`
- `frontend/tests/module83-search-freshness.test.mjs`
- `frontend/tests/module84-search-abuse.test.mjs`
- `frontend/tests/module85-search-experiments.test.mjs`
- `frontend/tests/recommendation-search-pagination.test.mjs`
- `frontend/tests/recruiter-candidate-search.test.mjs`

## Improved enterprise flow

**Target:** Enforce visibility before scoring/facets/export; cap query complexity; evaluate relevance/freshness; repair/reindex from durable source; protect tenant deletion propagation.

````mermaid
flowchart LR
    Actor[Authorized user / trusted event] --> UI[Accessible UI with explicit state]
    UI --> API[Validated Job, candidate and platform search command/query]
    API --> Auth[Identity, tenant, permission and consent]
    Auth --> Rules[Versioned Job, candidate and platform search rules and idempotency]
    Rules --> DB[(Owned durable state + audit history)]
    Rules -. when needed .-> Outbox[Durable side-effect intent]
    Outbox --> Worker[Bounded retry / reconciliation]
    Worker --> Downstream[Authorized integrations / projections]
    DB --> Observe[Correlation, metrics, alerts and recovery]
    Worker --> Observe
    Observe --> UI
    DB --> UI
````

## Module-specific improvements to verify or implement

- Enforce visibility before scoring/facets/export; cap query complexity; evaluate relevance/freshness; repair/reindex from durable source; protect tenant deletion propagation.
- Test this as a complete journey, including valid, invalid, denied, empty, concurrent, retry, provider outage, and persisted-success outcomes where applicable.
- Record the owning team, data classification, tenant scope, retention/deletion, API/event compatibility, alert/runbook, migration/rollback, and accessible UI acceptance.

## Acceptance gate

Close only when source-to-UI behavior matches the contract; role, tenant, duplicate, concurrency, and failure cases have reproducible evidence; data/migration behavior is safe; and the capability is routed in the selected production profile. Use [platform readiness](../platform-readiness.md) for shared controls.
