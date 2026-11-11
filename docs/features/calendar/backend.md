# Calendar backend

## Implementation inventory

The core package contains **258 Java source files**. This inventory is generated from the current source tree and should be refreshed when ownership changes.

### Controllers

- `CalendarAdminController.java`
- `CalendarAnalyticsController.java`
- `CalendarAutomationController.java`
- `CalendarAvailabilityController.java`
- `CalendarConnectionController.java`
- `CalendarCoreController.java`
- `CalendarEventController.java`
- `CalendarInterviewController.java`
- `CalendarMeetingController.java`
- `CalendarNotificationController.java`
- `CalendarOperationsController.java`
- `CalendarPreferenceController.java`
- `CalendarRecurrenceController.java`
- `CalendarSecurityController.java`
- `CalendarTimezoneController.java`
- `CalendarViewController.java`
- `CalendarWebhookController.java`

### Service and use-case types

- `CalendarAdminService.java`
- `CalendarAnalyticsService.java`
- `CalendarAuthorizationService.java`
- `CalendarAutomationService.java`
- `CalendarAvailabilityService.java`
- `CalendarConflictReconciliationService.java`
- `CalendarDegradationService.java`
- `CalendarDisasterRecoveryService.java`
- `CalendarEventService.java`
- `CalendarIntegrationService.java`
- `CalendarMeetingService.java`
- `CalendarNotificationService.java`
- `CalendarOAuthService.java`
- `CalendarPreferenceService.java`
- `CalendarPrivacyService.java`
- `CalendarProviderService.java`
- `CalendarRecurrenceService.java`
- `CalendarSecurityAuditService.java`
- `CalendarSecurityService.java`
- `CalendarService.java`
- `CalendarTimezoneService.java`
- `CalendarViewService.java`
- `CalendarWebhookSecurityService.java`
- `IcsGenerationService.java`
- `TokenEncryptionService.java`

### Persistence types

- `AvailabilitySlotRepository.java`
- `CalendarAuditLogRepository.java`
- `CalendarConnectionRepository.java`
- `CalendarEventRepository.java`
- `CalendarEventRescheduleHistoryRepository.java`
- `CalendarParticipantRepository.java`
- `CalendarPermissionRepository.java`
- `CalendarPrivacyRequestRepository.java`
- `CalendarReminderRepository.java`
- `CalendarRepository.java`
- `CalendarSecuritySettingsRepository.java`
- `CalendarSyncConflictRepository.java`
- `CalendarSyncHistoryRepository.java`
- `CalendarUserPreferenceRepository.java`
- `CalendarWebhookDeliveryRepository.java`
- `CompanyHolidayRepository.java`
- `CompanySchedulingPolicyRepository.java`
- `EventAttendanceHistoryRepository.java`
- `EventAttendanceRepository.java`
- `ExternalCalendarEventRepository.java`
- `OAuthStateRepository.java`
- `UserAvailabilityExceptionRepository.java`
- `UserWorkingHoursRepository.java`

## Tests

37 test source files were found under the matching core test package.

Keep domain rules in services/use cases, request validation in DTOs, and authorization/tenant predicates at the service and data access boundary. Avoid cross-domain repository writes that bypass the owning domain.

## Source of truth

Review src/main/java/com/hyrrapp/modules/calendar/ alongside src/test/java/, the active application configuration, and the applicable database migration. This inventory does not guarantee that every listed class is active at runtime.

## Request-to-data flow

```mermaid
sequenceDiagram
    actor Caller
    participant Entry as CalendarAdminController
    participant Guard as Validation and authorization
    participant UseCase as CalendarAdminServiceImpl
    participant Store as AvailabilitySlotRepository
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

**Source path:** `src/main/java/com/hyrrapp/modules/calendar/`. Primary classes: `CalendarAdminController`, `CalendarAdminServiceImpl`, `AvailabilitySlotRepository`, and `AvailabilitySlot`.

### Handoffs

  - `CalendarMeetingServiceImpl.java`
  - `GoogleCalendarProvider.java`
  - `MicrosoftCalendarProvider.java`

Confirm the concrete method, transaction boundary, repository predicate, and event/provider behavior before changing implementation. Read and write paths can have different controllers and authorization policies.

## Automation deduplication

Calendar automation checks outbox existence by event type and aggregate identity instead of loading the entire outbox for each sweep. The lookup is supported by `idx_outbox_type_aggregate` in the manual migration and outbox entity index declaration.

