# Resume parsing and intelligence audit

**Capability:** `resume-intelligence`  
**Static status:** source/UI/test inventory captured; production behavior **UNVERIFIED**.  
**Core source path:** `src/main/java/com/hyrrapp/modules/resumeintelligence/`  
**Feature documentation:** [Overview](../../features/resume-intelligence/overview.md) | [Flow](../../features/resume-intelligence/flow.md) | [Backend](../../features/resume-intelligence/backend.md) | [UI](../../features/resume-intelligence/ui.md) | [Contracts/security/data](../../features/resume-intelligence/contracts-security-data.md)

## Current state and evidence

`src/main/java/com/hyrrapp/modules/resumeintelligence/` contains **389 Java files**. Source presence is not runtime activation. Matching local core test files: **44**. Counts are files, not test methods, passing checks, or runtime routes.

The current diagram is the feature guide's documented flow. Treat it as a hypothesis to check against the actual controller, service, repository, frontend caller, tests, and enabled deployment profile.

## Current documented flow

**Primary user action:** Document is parsed into candidate profile signals.

````mermaid
sequenceDiagram
    actor Caller as User or triggering process
    participant UI as Feature UI or API client
    participant Client as Feature request client
    participant Entry as ResumeJobAlignmentController
    participant Guard as Validation and access policy
    participant Logic as ResumeJobAlignmentServiceImpl
    participant Store as ResumeContactExtractionRepository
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

- `frontend/app/admin/resume-monitoring/resume-monitoring.js`
- `frontend/app/admin/resume-monitoring/resume-monitoring.html`
- `frontend/app/admin/resume-monitoring/resume-monitoring.css`
- `frontend/app/admin/resume-monitoring/resume-monitoring.api.js`
- `frontend/app/admin/resume-intelligence/resume-intelligence.js`

### Local core test source files

- `src/test/java/com/hyrrapp/modules/resumeintelligence/alignment/ResumeJobAlignmentServiceTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/candidate/CandidateResumeIntelligenceControllerTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/candidate/CandidateResumeIntelligenceServiceTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/comparison/ResumeVersionComparisonServiceTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/contact/engine/ResumeContactExtractionEngineTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/contact/service/ResumeContactExtractionSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/controller/ResumeIntelligenceAdminControllerTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/duplicate/CandidateRecordReconciliationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/duplicate/ResumeDuplicateDetectionServiceTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/enrichment/controller/CandidateProfileEnrichmentControllerTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/enrichment/engine/ProfileEnrichmentPolicyEngineTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/enrichment/service/CandidateProfileEnrichmentServiceTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/experience/engine/ResumeExperienceExtractionEngineTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/experience/service/ResumeExperienceExtractionSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/extraction/extractor/DocumentFormatExtractorTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/extraction/normalizer/TextNormalizerTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/extraction/service/DocumentTextExtractionSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/layout/engine/ResumeLayoutAdaptationEngineTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/layout/service/ResumeFormatCompatibilitySecurityTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/monitoring/ResumeProcessingMonitoringServiceTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/orchestration/ResumeProcessingControllerTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/orchestration/ResumeProcessingJobServiceTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/orchestration/ResumeProcessingStateEngineTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/production/ResumeIntelligenceProductionReadinessE2ETest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/provenance/ResumeExtractionProvenanceEngineTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/provenance/ResumeExtractionProvenanceSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/qualifications/engine/ResumeQualificationsExtractionEngineTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/qualifications/service/ResumeQualificationsExtractionSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/quality/ResumeQualityAssessmentEngineTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/quality/ResumeQualityAssessmentSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/quota/ResumeParsingQuotaControllerTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/quota/ResumeParsingQuotaServiceTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/review/controller/ResumeReviewControllerTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/review/engine/ResumeReviewStateMachineTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/review/service/ResumeExtractionStagingServiceTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/section/engine/ResumeSectionFsmEngineTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/section/service/ResumeSectionRecognitionSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/service/ResumeIntelligenceReadinessServiceTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/skills/engine/ResumeSkillCanonicalizationEngineTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/skills/service/ResumeSkillCanonicalizationSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/timeline/ResumeEmploymentTimelineEngineTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/timeline/ResumeEmploymentTimelineSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/versioning/ResumeVersionDomainAndPersistenceTest.java`
- `src/test/java/com/hyrrapp/modules/resumeintelligence/versioning/ResumeVersionSecurityAndServiceTest.java`

### Filename-matched frontend test source files

- `frontend/tests/referral-resume-completeness.test.mjs`
- `frontend/tests/referral-resume-intelligence.test.mjs`
- `frontend/tests/resume-async-orchestration.test.mjs`
- `frontend/tests/resume-contact-extraction.test.mjs`
- `frontend/tests/resume-document-ingestion.test.mjs`
- `frontend/tests/resume-employment-timeline.test.mjs`
- `frontend/tests/resume-experience-extraction.test.mjs`
- `frontend/tests/resume-extraction-provenance.test.mjs`
- `frontend/tests/resume-intelligence-candidate.test.mjs`
- `frontend/tests/resume-intelligence-readiness.test.mjs`
- `frontend/tests/resume-job-alignment.test.mjs`
- `frontend/tests/resume-layout-adaptation.test.mjs`
- `frontend/tests/resume-monitoring.test.mjs`
- `frontend/tests/resume-parsing-quota.test.mjs`
- `frontend/tests/resume-qualifications-extraction.test.mjs`
- `frontend/tests/resume-quality-assessment.test.mjs`
- `frontend/tests/resume-review-workflow.test.mjs`
- `frontend/tests/resume-section-recognition.test.mjs`
- `frontend/tests/resume-skills-canonicalization.test.mjs`
- `frontend/tests/resume-text-extraction.test.mjs`
- `frontend/tests/resume-version-comparison.test.mjs`
- `frontend/tests/resume-version-management.test.mjs`

## Improved enterprise flow

**Target:** Track parser/model version and provenance/confidence; allow correction; bound hostile file resource use; test languages/poor scans; monitor fairness and deletion of derived data.

````mermaid
flowchart LR
    Actor[Authorized user / trusted event] --> UI[Accessible UI with explicit state]
    UI --> API[Validated Resume parsing and intelligence command/query]
    API --> Auth[Identity, tenant, permission and consent]
    Auth --> Rules[Versioned Resume parsing and intelligence rules and idempotency]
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

- Track parser/model version and provenance/confidence; allow correction; bound hostile file resource use; test languages/poor scans; monitor fairness and deletion of derived data.
- Test this as a complete journey, including valid, invalid, denied, empty, concurrent, retry, provider outage, and persisted-success outcomes where applicable.
- Record the owning team, data classification, tenant scope, retention/deletion, API/event compatibility, alert/runbook, migration/rollback, and accessible UI acceptance.

## Acceptance gate

Close only when source-to-UI behavior matches the contract; role, tenant, duplicate, concurrency, and failure cases have reproducible evidence; data/migration behavior is safe; and the capability is routed in the selected production profile. Use [platform readiness](../platform-readiness.md) for shared controls.
