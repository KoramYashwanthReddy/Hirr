# Calendar integration audit

**Capability:** `calendar`  
**Static status:** source/UI/test inventory captured; production behavior **UNVERIFIED**.  
**Core source path:** `src/main/java/com/hyrrapp/modules/calendar/`  
**Feature documentation:** [Overview](../../features/calendar/overview.md) | [Flow](../../features/calendar/flow.md) | [Backend](../../features/calendar/backend.md) | [UI](../../features/calendar/ui.md) | [Contracts/security/data](../../features/calendar/contracts-security-data.md)

## Current state and evidence

`src/main/java/com/hyrrapp/modules/calendar/` contains **258 Java files**. Source presence is not runtime activation. Matching local core test files: **37**. Counts are files, not test methods, passing checks, or runtime routes.

The current diagram is the feature guide's documented flow. Treat it as a hypothesis to check against the actual controller, service, repository, frontend caller, tests, and enabled deployment profile.

## Current documented flow

**Primary user action:** Authorized user connects calendar and schedules interviews.

````mermaid
sequenceDiagram
    actor Caller as User or triggering process
    participant UI as Feature UI or API client
    participant Client as Feature request client
    participant Entry as CalendarAdminController
    participant Guard as Validation and access policy
    participant Logic as CalendarAdminServiceImpl
    participant Store as AvailabilitySlotRepository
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

- `frontend/app/user/calendar/calendar.js`
- `frontend/app/user/calendar/calendar.html`
- `frontend/app/user/calendar/calendar.css`
- `frontend/app/admin/calendar/index.html`
- `frontend/app/company-admin/calendar/index.html`

### Local core test source files

- `src/test/java/com/hyrrapp/modules/calendar/CalendarIntegrationSynchronizationAndWebhookReliabilityTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/controller/CalendarAdminIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/controller/CalendarAvailabilityIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/controller/CalendarControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/controller/CalendarCoreControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/controller/CalendarEventControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/controller/CalendarEventLifecycleIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/controller/CalendarFrontendRoutingIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/controller/CalendarMeetingIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/controller/CalendarModule15EndToEndSecurityAndReliabilityTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/controller/CalendarModule16CrossModuleIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/controller/CalendarModule17ProductionReadinessTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/controller/CalendarModule18FinalAcceptanceAndUatTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/controller/CalendarModule19AdvancedViewsAndPersonalizationTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/controller/CalendarModule20AdvancedRecurrenceAndSchedulingTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/controller/CalendarModule21SyncAndConflictReconciliationTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/controller/CalendarModule22AutomationAndWorkflowTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/controller/CalendarModule23AnalyticsAndReportsTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/controller/CalendarModule24SecurityPrivacyAndComplianceTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/controller/CalendarModule25ScalabilityAndDisasterRecoveryTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/controller/CalendarNotificationAndReminderIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/controller/CalendarParticipantIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/controller/CalendarReschedulingCancellationAttendanceIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/controller/CalendarTimezoneAndExternalSyncIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/controller/CalendarViewsIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/controller/InterviewCalendarIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/ics/IcsGenerationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/mapper/CalendarMapperTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/Module31CalendarAvailabilityIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/Module33CalendarSchedulingIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/provider/CalendarProviderRegistryTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/repository/CalendarPersistenceTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/security/CalendarSecurityIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/security/TokenEncryptionServiceTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/service/CalendarAuthorizationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/service/CalendarIntegrationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/calendar/service/CalendarOAuthServiceTest.java`

### Filename-matched frontend test source files

- No filename-matched frontend test found; shared or browser tests may still exercise this capability.

## Improved enterprise flow

**Target:** Secure OAuth/token lifecycle; handle DST/timezones, conflicts, retries and duplicate events; reconcile provider changes; protect meeting URLs and minimize exposed details.

````mermaid
flowchart LR
    Actor[Authorized user / trusted event] --> UI[Accessible UI with explicit state]
    UI --> API[Validated Calendar integration command/query]
    API --> Auth[Identity, tenant, permission and consent]
    Auth --> Rules[Versioned Calendar integration rules and idempotency]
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

- Secure OAuth/token lifecycle; handle DST/timezones, conflicts, retries and duplicate events; reconcile provider changes; protect meeting URLs and minimize exposed details.
- Test this as a complete journey, including valid, invalid, denied, empty, concurrent, retry, provider outage, and persisted-success outcomes where applicable.
- Record the owning team, data classification, tenant scope, retention/deletion, API/event compatibility, alert/runbook, migration/rollback, and accessible UI acceptance.

## Acceptance gate

Close only when source-to-UI behavior matches the contract; role, tenant, duplicate, concurrency, and failure cases have reproducible evidence; data/migration behavior is safe; and the capability is routed in the selected production profile. Use [platform readiness](../platform-readiness.md) for shared controls.
