# Company backend

## Implementation inventory

The core package contains **399 Java source files**. This inventory is generated from the current source tree and should be refreshed when ownership changes.

### Controllers

- `AdminCompanyController.java`
- `AdminVerificationCenterController.java`
- `CompanyBrandingController.java`
- `CompanyDuplicateController.java`
- `CompanyJobController.java`
- `CompanyManagementController.java`
- `CompanyRegistrationController.java`
- `CompanyRegistrationFlowController.java`
- `CompanyTenantController.java`
- `CompanyVerificationController.java`
- `CompanyViewController.java`
- `CompanyWorkProfileController.java`
- `DepartmentController.java`
- `PublicInvitationController.java`
- `RoleActivationController.java`
- `VerificationAuditController.java`
- `VerificationBackgroundJobController.java`
- `VerificationBulkActionController.java`
- `VerificationOperationalHealthController.java`
- `VerificationPermissionController.java`
- `VerificationReportController.java`
- `VerificationSecurityController.java`
- `VerificationSlaController.java`
- `VerificationWorkflowConfigController.java`

### Service and use-case types

- `AdminVerificationService.java`
- `CompanyAccessPolicyService.java`
- `CompanyActivityLogService.java`
- `CompanyApprovalService.java`
- `CompanyBrandingService.java`
- `CompanyBrandingStorageService.java`
- `CompanyChangeRequestService.java`
- `CompanyContextService.java`
- `CompanyDocumentService.java`
- `CompanyInvitationService.java`
- `CompanyJobService.java`
- `CompanyOwnershipTransferService.java`
- `CompanyProfileService.java`
- `CompanyRegistrationOtpService.java`
- `CompanyRegistrationService.java`
- `CompanyRegistrationWorkflowService.java`
- `CompanyRolePermissionService.java`
- `CompanyTeamService.java`
- `CompanyTenantService.java`
- `CompanyVerificationContractService.java`
- `CompanyVerificationNotificationService.java`
- `CompanyVerificationStatusSynchronizationService.java`
- `CompanyWorkflowEngineService.java`
- `CompanyWorkProfileService.java`
- `DepartmentService.java`
- `DuplicateCompanyDetectorService.java`
- `DuplicateInvestigationService.java`
- `IdempotencyService.java`
- `LocalFileSystemCompanyBrandingStorageService.java`
- `RiskEvaluationService.java`

### Persistence types

- `CompanyRepository.java`
- `CompanyActivityLogRepository.java`
- `CompanyChangeRequestRepository.java`
- `CompanyDocumentRepository.java`
- `CompanyDuplicateInvestigationRepository.java`
- `CompanyInvitationRepository.java`
- `CompanyMediaRepository.java`
- `CompanyMemberRepository.java`
- `CompanyOnboardingRepository.java`
- `CompanyOwnershipTransferRepository.java`
- `CompanyRegistrationDraftRepository.java`
- `CompanyRegistrationEmailVerificationSessionRepository.java`
- `CompanyRolePermissionRepository.java`
- `CompanyVerificationCaseRepository.java`
- `CompanyVerificationRepository.java`
- `CompanyVerificationSyncEventRepository.java`
- `DepartmentRepository.java`
- `RoleActivationProfileRepository.java`
- `VerificationAuditEventRepository.java`
- `VerificationBackgroundJobRepository.java`
- `VerificationBulkItemResultRepository.java`
- `VerificationBulkOperationRepository.java`
- `VerificationCaseSlaTrackerRepository.java`
- `VerificationChangeRequestRepository.java`
- `VerificationConversationRepository.java`
- `VerificationDocumentRepository.java`
- `VerificationEscalationHistoryRepository.java`
- `VerificationEventRepository.java`
- `VerificationMessageReadStateRepository.java`
- `VerificationMessageRepository.java`

## Tests

73 test source files were found under the matching core test package.

Keep domain rules in services/use cases, request validation in DTOs, and authorization/tenant predicates at the service and data access boundary. Avoid cross-domain repository writes that bypass the owning domain.

## Source of truth

Review src/main/java/com/hyrrapp/modules/company/ alongside src/test/java/, the active application configuration, and the applicable database migration. This inventory does not guarantee that every listed class is active at runtime.

## Request-to-data flow

```mermaid
sequenceDiagram
    actor Caller
    participant Entry as CompanyRegistrationController
    participant Guard as Validation and authorization
    participant UseCase as CompanyRegistrationService
    participant Store as CompanyRepository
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

**Source path:** `src/main/java/com/hyrrapp/modules/company/`. Primary classes: `CompanyRegistrationController`, `CompanyRegistrationService`, `CompanyRepository`, and `ApiIdempotencyRecord`.

### Handoffs

  - `CompanyVerificationStatusSynchronizationService.java`

Confirm the concrete method, transaction boundary, repository predicate, and event/provider behavior before changing implementation. Read and write paths can have different controllers and authorization policies.

