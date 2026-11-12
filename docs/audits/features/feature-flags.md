# Feature flags audit

**Capability:** `feature-flags`  
**Static status:** source/UI/test inventory captured; production behavior **UNVERIFIED**.  
**Core source path:** `src/main/java/com/hyrrapp/modules/featureflag/`  
**Feature documentation:** [Overview](../../features/feature-flags/overview.md) | [Flow](../../features/feature-flags/flow.md) | [Backend](../../features/feature-flags/backend.md) | [UI](../../features/feature-flags/ui.md) | [Contracts/security/data](../../features/feature-flags/contracts-security-data.md)

## Current state and evidence

`src/main/java/com/hyrrapp/modules/featureflag/` contains **164 Java files**. Source presence is not runtime activation. Matching local core test files: **30**. Counts are files, not test methods, passing checks, or runtime routes.

The current diagram is the feature guide's documented flow. Treat it as a hypothesis to check against the actual controller, service, repository, frontend caller, tests, and enabled deployment profile.

## Current documented flow

**Primary user action:** Operator evaluates or changes a rollout.

````mermaid
sequenceDiagram
    actor Caller as User or triggering process
    participant UI as Feature UI or API client
    participant Client as Feature request client
    participant Entry as CompanyFeatureAnalyticsController
    participant Guard as Validation and access policy
    participant Logic as FeatureFlagServiceImpl
    participant Store as EnvironmentRepository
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

- See the linked feature UI guide; no direct UI file path was listed there.

### Local core test source files

- `src/test/java/com/hyrrapp/modules/featureflag/controller/FeatureEvaluationIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/featureflag/controller/SuperAdminCompanyOverrideControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/featureflag/controller/SuperAdminEnvironmentControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureAnalyticsControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureAuditControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureDependencyControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureFlagControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureScheduleControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/featureflag/controller/SuperAdminRolloutControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/featureflag/controller/SuperAdminTargetingRuleControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/featureflag/repository/EnvironmentRepositoryTest.java`
- `src/test/java/com/hyrrapp/modules/featureflag/repository/FeatureFlagRepositoryTest.java`
- `src/test/java/com/hyrrapp/modules/featureflag/repository/FeatureFlagRolloutRepositoryTest.java`
- `src/test/java/com/hyrrapp/modules/featureflag/repository/TargetingRuleRepositoryTest.java`
- `src/test/java/com/hyrrapp/modules/featureflag/service/CompanyOverrideEvaluationTest.java`
- `src/test/java/com/hyrrapp/modules/featureflag/service/CompanyOverrideServiceTest.java`
- `src/test/java/com/hyrrapp/modules/featureflag/service/DeterministicRolloutBucketServiceTest.java`
- `src/test/java/com/hyrrapp/modules/featureflag/service/EnvironmentServiceTest.java`
- `src/test/java/com/hyrrapp/modules/featureflag/service/FeatureAnalyticsServiceTest.java`
- `src/test/java/com/hyrrapp/modules/featureflag/service/FeatureAuditServiceTest.java`
- `src/test/java/com/hyrrapp/modules/featureflag/service/FeatureDependencyEvaluationTest.java`
- `src/test/java/com/hyrrapp/modules/featureflag/service/FeatureDependencyServiceTest.java`
- `src/test/java/com/hyrrapp/modules/featureflag/service/FeatureEvaluationAnalyticsHookTest.java`
- `src/test/java/com/hyrrapp/modules/featureflag/service/FeatureEvaluationEngineTest.java`
- `src/test/java/com/hyrrapp/modules/featureflag/service/FeatureFlagServiceTest.java`
- `src/test/java/com/hyrrapp/modules/featureflag/service/FeatureScheduleExecutionEngineTest.java`
- `src/test/java/com/hyrrapp/modules/featureflag/service/FeatureScheduleServiceTest.java`
- `src/test/java/com/hyrrapp/modules/featureflag/service/FeatureScheduleTimeServiceTest.java`
- `src/test/java/com/hyrrapp/modules/featureflag/service/RolloutServiceTest.java`
- `src/test/java/com/hyrrapp/modules/featureflag/service/TargetingRuleServiceTest.java`

### Filename-matched frontend test source files

- No filename-matched frontend test found; shared or browser tests may still exercise this capability.

## Improved enterprise flow

**Target:** Restrict and audit targeting; deterministic buckets; prevent cycles; define fallback/expiry/owner; keep flags out of authorization; remove stale flags.

````mermaid
flowchart LR
    Actor[Authorized user / trusted event] --> UI[Accessible UI with explicit state]
    UI --> API[Validated Feature flags command/query]
    API --> Auth[Identity, tenant, permission and consent]
    Auth --> Rules[Versioned Feature flags rules and idempotency]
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

- Restrict and audit targeting; deterministic buckets; prevent cycles; define fallback/expiry/owner; keep flags out of authorization; remove stale flags.
- Test this as a complete journey, including valid, invalid, denied, empty, concurrent, retry, provider outage, and persisted-success outcomes where applicable.
- Record the owning team, data classification, tenant scope, retention/deletion, API/event compatibility, alert/runbook, migration/rollback, and accessible UI acceptance.

## Acceptance gate

Close only when source-to-UI behavior matches the contract; role, tenant, duplicate, concurrency, and failure cases have reproducible evidence; data/migration behavior is safe; and the capability is routed in the selected production profile. Use [platform readiness](../platform-readiness.md) for shared controls.
