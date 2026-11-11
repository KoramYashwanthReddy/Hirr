# User backend

## Implementation inventory

The core package contains **159 Java source files**. This inventory is generated from the current source tree and should be refreshed when ownership changes.

### Controllers

- `AdminAuditLogController.java`
- `AdminDashboardController.java`
- `AdminProfileGovernanceController.java`
- `AdminUserController.java`
- `JobAlertController.java`
- `JobPreferenceController.java`
- `OnboardingController.java`
- `ProfileAnalyticsController.java`
- `ProfileController.java`
- `ProfilePrivacyController.java`
- `UserController.java`
- `UserDataLifecycleController.java`
- `UserJobController.java`

### Service and use-case types

- `AdminDashboardService.java`
- `DataRetentionService.java`
- `JobAlertService.java`
- `LocalFileSystemProfileDocumentStorageService.java`
- `OnboardingService.java`
- `ProfileAnalyticsService.java`
- `ProfileCompletionService.java`
- `ProfileDocumentStorageService.java`
- `ProfileGovernanceService.java`
- `ProfilePrivacyService.java`
- `ProfileService.java`
- `UserDataLifecycleService.java`
- `UserService.java`

### Persistence types

- `JobAlertDeliveryRepository.java`
- `JobAlertRepository.java`
- `SkillRepository.java`
- `UserCareerBreakRepository.java`
- `UserCareerGoalRepository.java`
- `UserCauseRepository.java`
- `UserCertificationRepository.java`
- `UserConsentHistoryRepository.java`
- `UserConsentRepository.java`
- `UserCorrectionRequestRepository.java`
- `UserCourseRepository.java`
- `UserDataExportRequestRepository.java`
- `UserDeletionRequestRepository.java`
- `UserDocumentRepository.java`
- `UserEducationRepository.java`
- `UserExperienceProfileRepository.java`
- `UserExperienceRepository.java`
- `UserHonorRepository.java`
- `UserJobPreferenceRepository.java`
- `UserOnboardingProgressRepository.java`
- `UserOrganizationRepository.java`
- `UserPatentRepository.java`
- `UserProfileMetricSnapshotRepository.java`
- `UserProfilePrivacyRepository.java`
- `UserProfileRecommendationStateRepository.java`
- `UserProfileRepository.java`
- `UserProfileViewRepository.java`
- `UserProjectRepository.java`
- `UserPublicationRepository.java`
- `UserSkillRepository.java`

## Tests

8 test source files were found under the matching core test package.

Keep domain rules in services/use cases, request validation in DTOs, and authorization/tenant predicates at the service and data access boundary. Avoid cross-domain repository writes that bypass the owning domain.

## Source of truth

Review src/main/java/com/hyrrapp/modules/user/ alongside src/test/java/, the active application configuration, and the applicable database migration. This inventory does not guarantee that every listed class is active at runtime.

## Request-to-data flow

```mermaid
sequenceDiagram
    actor Caller
    participant Entry as AdminAuditLogController
    participant Guard as Validation and authorization
    participant UseCase as UserDataLifecycleServiceImpl
    participant Store as JobAlertDeliveryRepository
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

**Source path:** `src/main/java/com/hyrrapp/modules/user/`. Primary classes: `AdminAuditLogController`, `UserDataLifecycleServiceImpl`, `JobAlertDeliveryRepository`, and `JobAlertDelivery`.

### Handoffs

  - No direct outbound HTTP, event-publisher, or provider adapter match was found in this package; check neighboring domains for indirect calls.

Confirm the concrete method, transaction boundary, repository predicate, and event/provider behavior before changing implementation. Read and write paths can have different controllers and authorization policies.

