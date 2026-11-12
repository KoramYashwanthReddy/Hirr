# Candidate/job recommendations audit

**Capability:** `recommendation`  
**Static status:** source/UI/test inventory captured; production behavior **UNVERIFIED**.  
**Core source path:** `src/main/java/com/hyrrapp/modules/recommendation/`  
**Feature documentation:** [Overview](../../features/recommendation/overview.md) | [Flow](../../features/recommendation/flow.md) | [Backend](../../features/recommendation/backend.md) | [UI](../../features/recommendation/ui.md) | [Contracts/security/data](../../features/recommendation/contracts-security-data.md)

## Current state and evidence

`src/main/java/com/hyrrapp/modules/recommendation/` contains **350 Java files**. Source presence is not runtime activation. Matching local core test files: **80**. Counts are files, not test methods, passing checks, or runtime routes.

The current diagram is the feature guide's documented flow. Treat it as a hypothesis to check against the actual controller, service, repository, frontend caller, tests, and enabled deployment profile.

## Current documented flow

**Primary user action:** System ranks eligible jobs or candidates.

````mermaid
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
````

### UI paths listed by the feature guide

- `frontend/app/user/dashboard/candidate-recommendations.js`
- `frontend/app/user/profile/recommendation-modal/recommendation-modal.js`
- `frontend/app/user/profile/recommendation-modal/recommendation-modal.html`
- `frontend/app/user/profile/recommendation-modal/recommendation-modal.css`
- `frontend/app/user/profile/recommendation-modal/recommendation-modal.api.js`

### Local core test source files

- `src/test/java/com/hyrrapp/modules/recommendation/analytics/controller/RecommendationAnalyticsControllerTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/analytics/service/RecommendationQualityAnalyticsServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/BehavioralIntentAndDimensionTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/cache/controller/RecommendationCacheOperationsControllerTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/cache/service/RecommendationCacheKeyBuilderTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/cache/service/RecommendationCacheServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/CandidateDiscoveryControllerTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/CandidateDiscoveryServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/CandidateJobMatchingControllerTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/CandidateJobMatchingServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/CareerIntelligenceControllerTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/CareerIntelligenceServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/CompanyRecommendationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/controller/RecommendationDiversityControllerTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/controller/RecommendationSearchPaginationIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/criteria/RecommendationSearchFilterValidatorTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/e2e/RecommendationModule40EndToEndVerificationTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/event/controller/RecommendationEventOperationsControllerTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/event/service/RecommendationEventUpdateServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/experiment/controller/RecommendationExperimentControllerTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/experiment/service/RecommendationExperimentServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/explainability/controller/RecommendationExplainabilityControllerTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/explainability/ExplainableMatchScoringControllerTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/explainability/ExplainableMatchScoringServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/explainability/service/RecommendationExplainabilityServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/FeedbackTypeTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/HiringActionRecommendationControllerTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/HiringActionRecommendationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/integration/controller/RecommendationIntegrationControllerTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/integration/RecommendationLifecycleE2EIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/integration/service/RecommendationIntegrationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/InterviewPrepRecommendationControllerTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/InterviewPrepRecommendationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/JobRecommendationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/Module24JobRecommendationAndSkillsGapTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/Module26RecommendationIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/Module31RecommendationEngineTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/Module32RecommendationGovernanceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/observability/RecommendationObservabilityModule39Test.java`
- `src/test/java/com/hyrrapp/modules/recommendation/PeopleRecommendationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/performance/RecommendationPerformanceAndResilienceModule38Test.java`
- `src/test/java/com/hyrrapp/modules/recommendation/PersonalizedJobRecommendationEngineTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/RecommendationActivitySignalServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/RecommendationActivityTypeTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/RecommendationCategoryTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/RecommendationConfigServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/RecommendationCriteriaValidationTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/RecommendationDataRetentionServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/RecommendationDtoSerializationTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/RecommendationFeedbackControllerTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/RecommendationFeedbackServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/RecommendationFeedControllerTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/RecommendationHistoryServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/RecommendationHistoryTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/RecommendationMapperTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/RecommendationPersistenceEntityTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/RecommendationPersistenceServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/RecommendationPreferenceControllerTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/RecommendationPreferenceServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/RecommendationRankingControllerTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/RecommendationSecurityValidatorTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/RecommendationTrackingControllerTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/RecommendationTrackingServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/repository/RecommendationRepositoryIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/scheduler/controller/RecommendationSchedulerOperationsControllerTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/scheduler/service/RecommendationBackgroundTaskServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/security/RecommendationSecurityAndTenantIsolationTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/security/RecommendationSecurityHardeningModule37Test.java`
- `src/test/java/com/hyrrapp/modules/recommendation/service/RecommendationDiversityFreshnessServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/service/RecruiterCandidateSearchModule20Test.java`
- `src/test/java/com/hyrrapp/modules/recommendation/SimilarCandidateServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/SimilarJobRecommendationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/SkillGapRecommendationControllerTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/SkillGapRecommendationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/TalentPoolRecommendationControllerTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/TalentPoolRecommendationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/UnifiedRecommendationRankingServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/UserInterestProfileControllerTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/UserInterestProfilingServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/UserRecommendationPreferenceTest.java`

### Filename-matched frontend test source files

- `frontend/tests/candidate-job-matching.test.mjs`
- `frontend/tests/career-growth-recommendations.test.mjs`
- `frontend/tests/company-recommendation-dashboard.test.mjs`
- `frontend/tests/hiring-action-recommendations.test.mjs`
- `frontend/tests/interview-prep-recommendations.test.mjs`
- `frontend/tests/match-explanation.test.mjs`
- `frontend/tests/module66-skill-matching.test.mjs`
- `frontend/tests/module67-eligibility-matching.test.mjs`
- `frontend/tests/module68-match-explanation.test.mjs`
- `frontend/tests/network-discovery-recommendations.test.mjs`
- `frontend/tests/recommendation-analytics.test.mjs`
- `frontend/tests/recommendation-caching.test.mjs`
- `frontend/tests/recommendation-diversity-freshness.test.mjs`
- `frontend/tests/recommendation-events.test.mjs`
- `frontend/tests/recommendation-experiments.test.mjs`
- `frontend/tests/recommendation-explainability.test.mjs`
- `frontend/tests/recommendation-integration.test.mjs`
- `frontend/tests/recommendation-scheduling.test.mjs`
- `frontend/tests/recommendation-search-pagination.test.mjs`

## Improved enterprise flow

**Target:** Version signals/weights; evaluate relevance/fairness/drift; explain actual ranking; support preferences/feedback; protect sensitive inference and roll back poor changes.

````mermaid
flowchart LR
    Actor[Authorized user / trusted event] --> UI[Accessible UI with explicit state]
    UI --> API[Validated Candidate/job recommendations command/query]
    API --> Auth[Identity, tenant, permission and consent]
    Auth --> Rules[Versioned Candidate/job recommendations rules and idempotency]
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

- Version signals/weights; evaluate relevance/fairness/drift; explain actual ranking; support preferences/feedback; protect sensitive inference and roll back poor changes.
- Test this as a complete journey, including valid, invalid, denied, empty, concurrent, retry, provider outage, and persisted-success outcomes where applicable.
- Record the owning team, data classification, tenant scope, retention/deletion, API/event compatibility, alert/runbook, migration/rollback, and accessible UI acceptance.

## Acceptance gate

Close only when source-to-UI behavior matches the contract; role, tenant, duplicate, concurrency, and failure cases have reproducible evidence; data/migration behavior is safe; and the capability is routed in the selected production profile. Use [platform readiness](../platform-readiness.md) for shared controls.
