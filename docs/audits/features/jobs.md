# Job postings and discovery lifecycle audit

**Capability:** `jobs`  
**Static status:** source/UI/test inventory captured; production behavior **UNVERIFIED**.  
**Core source path:** `src/main/java/com/hyrrapp/modules/jobs/`  
**Feature documentation:** [Overview](../../features/jobs/overview.md) | [Flow](../../features/jobs/flow.md) | [Backend](../../features/jobs/backend.md) | [UI](../../features/jobs/ui.md) | [Contracts/security/data](../../features/jobs/contracts-security-data.md)

## Current state and evidence

`src/main/java/com/hyrrapp/modules/jobs/` contains **244 Java files**. Source presence is not runtime activation. Matching local core test files: **33**. Counts are files, not test methods, passing checks, or runtime routes.

The current diagram is the feature guide's documented flow. Treat it as a hypothesis to check against the actual controller, service, repository, frontend caller, tests, and enabled deployment profile.

## Current documented flow

**Primary user action:** Employer drafts, approves, publishes and closes a job.

````mermaid
sequenceDiagram
    actor Caller as User or triggering process
    participant UI as Feature UI or API client
    participant Client as Feature request client
    participant Entry as JobManagementController
    participant Guard as Validation and access policy
    participant Logic as JobManagementServiceImpl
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

### Additional working-tree job-quality implementation under audit

The current working tree also contains a job freshness/completeness evaluator in `src/main/java/com/hyrrapp/modules/jobs/quality/` and wires its DTO into job detail/search responses. The package currently includes the evaluator, interface, DTO, and status types; `JobQualityEvaluationServiceTest.java` and `frontend/tests/job-freshness-completeness.test.mjs` provide test source. These checks were **not run**.

```mermaid
flowchart LR
    Search[JobSearchServiceImpl] --> OptionalSearch[Optional quality-service injection]
    Details[JobDetailsServiceImpl] --> OptionalDetails[ObjectProvider quality-service]
    Mapper[JobDtoMapper] --> Manual[new JobQualityEvaluationServiceImpl]
    OptionalSearch --> Quality[Freshness + completeness DTO]
    OptionalDetails --> Quality
    Manual --> Quality
    Quality --> Response[Search/detail job response]
    Response --> Browser[Job detail UI badge]
```

**Audit findings to resolve before calling this feature enterprise-ready:**

- `JobDtoMapper` constructs the evaluator directly with `new`, bypassing Spring's configured `freshnessThresholdDays` and injected clock. Search/detail code uses optional Spring injection. This can make quality results differ by endpoint and configuration.
- `Clock.systemDefaultZone()` plus `LocalDateTime` timestamps can vary across nodes/regions. Use one injected policy clock and a canonical instant/timezone contract; test DST and mixed-zone deployments.
- The evaluator excludes `DRAFT`, `ARCHIVED`, and `REJECTED` but otherwise scores any state. Explicitly allowlist discoverable statuses and test paused, closed, expired, deleted, suspended, and unknown states.
- The completeness score marks employment type as mandatory in scoring but the `INCOMPLETE` core-field predicate omits it. Align policy, score and UI explanation.
- The frontend displays “Recently Confirmed” for `FRESH`, while freshness can be based on publication or creation timestamp; those do not necessarily prove an employer reconfirmed the vacancy. Use wording tied to the actual evidence (for example, verified/approved date) and do not imply a human confirmation that did not occur.
- Optional service injection and broad exception catches can silently omit quality metadata. Define whether absence is expected, add a metric/alert for evaluation failure, and keep job search/detail behavior consistent.
- The API clients fall back to another route on every non-OK response. Restrict fallback to an explicit compatibility condition (such as 404); do not mask 401/403 or retry 5xx by probing a second endpoint.
- Keep the DTO additive/backward-compatible, document its status/reason-code semantics, and verify response/cache/search projections all use the same policy version.

The relevant renderer `frontend/app/user/jobs/job-detail/job-detail.render.js` and API wrappers `frontend/app/user/job-detail/job-detail.api.js` and `frontend/app/user/match-explanation/match-explanation.api.js` are present in the working tree and should be included in review. The UI test checks fresh, stale, unknown and legacy-response presentation; it does not prove API contract, authorization, time-zone behavior or backend policy consistency.

### UI paths listed by the feature guide

- `frontend/app/user/jobs/jobs.js`
- `frontend/app/user/jobs/job-detail/job-detail.render.js` *(working-tree change; inspect against the job detail API contract)*
- `frontend/app/user/job-detail/job-detail.api.js` *(working-tree change; fallback behavior requires authorization/error review)*
- `frontend/app/user/match-explanation/match-explanation.api.js` *(working-tree change; fallback behavior requires authorization/error review)*
- `frontend/app/user/view-company/tabs/jobs/jobs.js`
- `frontend/app/user/view-company/tabs/jobs/jobs.html`
- `frontend/app/user/view-company/tabs/jobs/jobs.css`
- `frontend/app/user/job-detail/report-job-modal/views/spam-scam-form.js`
- `frontend/app/user/job-detail/report-job-modal/views/report-success-view.js`

### Local core test source files

- `src/test/java/com/hyrrapp/modules/jobs/quality/JobQualityEvaluationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/AdminJobOperationsIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/authenticity/VerifiedEmployerAndJobAuthenticityTrustNetworkTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/bulk/Module30BulkJobImportExportIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/CompanyAdminJobWorkspaceIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/CompanyOwnerJobWorkspaceIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/JobAuthorizationAndTenantIsolationIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/JobContractsAndValidationUnitTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/JobCreationFormAndDraftIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/JobDetailsAndEmployerTransparencyIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/JobDomainSchemaAndDataIntegrityIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/JobEditingAndConcurrencyIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/JobEligibilityAndApplicationIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/JobLifecycleAndSchedulingIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/JobManagementAndDynamicFormEngineIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/JobManagementServiceIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/JobPosterEligibilityAndVerificationIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/JobPromotionIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/JobsPostgresMigrationAndSchemaIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/JobStarredCollectionsAndAlertsIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/JobStructuredContentAndScreeningIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/JobSubscriptionEntitlementIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/JobTaxonomyAndClassificationIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/Module29JobAuthenticityAndFraudReportingIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/Module35JobAuditAndObservabilityIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/Module36DynamicJobFormEngineValidationTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/Module36SecurityAuthenticationAndAuthorizationTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/Module36SubscriptionConcurrencyAndPersistenceIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/Module37JobsEndToEndIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/Module40EnterpriseProductReadinessIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/RecruiterJobWorkspaceIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/seo/Module31JobSharingSeoAndSyndicationIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/jobs/SingleWriterEnforcementTest.java`

### Filename-matched frontend test source files

- `frontend/tests/admin-job-operations.test.mjs`
- `frontend/tests/candidate-job-matching.test.mjs`
- `frontend/tests/company-admin-job-workspace.test.mjs`
- `frontend/tests/company-owner-job-workspace.test.mjs`
- `frontend/tests/job-authorization-security.test.mjs`
- `frontend/tests/job-collections-alerts.test.mjs`
- `frontend/tests/job-creation-form.test.mjs`
- `frontend/tests/job-details-transparency.test.mjs`
- `frontend/tests/job-freshness-completeness.test.mjs`
- `frontend/tests/job-discovery-search.test.mjs`
- `frontend/tests/job-editing-concurrency.test.mjs`
- `frontend/tests/job-lifecycle.test.mjs`
- `frontend/tests/job-poster-eligibility-verification.test.mjs`
- `frontend/tests/job-promotions-featured.test.mjs`
- `frontend/tests/job-seeker-discovery-feed.test.mjs`
- `frontend/tests/job-structured-content-screening.test.mjs`
- `frontend/tests/job-taxonomy-classification.test.mjs`
- `frontend/tests/module25-job-application.test.mjs`
- `frontend/tests/module27-job-notifications.test.mjs`
- `frontend/tests/module28-job-analytics.test.mjs`
- `frontend/tests/module30-bulk-jobs.test.mjs`
- `frontend/tests/module31-job-sharing-seo.test.mjs`
- `frontend/tests/recruiter-job-workspace.test.mjs`
- `frontend/tests/referral-campaign-jobs.test.mjs`
- `frontend/tests/resume-job-alignment.test.mjs`
- `frontend/tests/super-admin-job-operations.test.mjs`

## Improved enterprise flow

**Target:** Gate publication server-side; version/concurrency and audit; structured salary/location/skills; moderation/expiry; SEO/canonical links; measure source quality and conversion.

````mermaid
flowchart LR
    Actor[Authorized user / trusted event] --> UI[Accessible UI with explicit state]
    UI --> API[Validated Job postings and discovery lifecycle command/query]
    API --> Auth[Identity, tenant, permission and consent]
    Auth --> Rules[Versioned Job postings and discovery lifecycle rules and idempotency]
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

- Gate publication server-side; version/concurrency and audit; structured salary/location/skills; moderation/expiry; SEO/canonical links; measure source quality and conversion.
- Test this as a complete journey, including valid, invalid, denied, empty, concurrent, retry, provider outage, and persisted-success outcomes where applicable.
- Record the owning team, data classification, tenant scope, retention/deletion, API/event compatibility, alert/runbook, migration/rollback, and accessible UI acceptance.

## Acceptance gate

Close only when source-to-UI behavior matches the contract; role, tenant, duplicate, concurrency, and failure cases have reproducible evidence; data/migration behavior is safe; and the capability is routed in the selected production profile. Use [platform readiness](../platform-readiness.md) for shared controls.
