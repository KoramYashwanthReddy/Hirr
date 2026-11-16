# company backend architecture

Controllers:

- src/main/java/com/hyrrapp/modules/company/controller/AdminCompanyController.java
- src/main/java/com/hyrrapp/modules/company/controller/AdminVerificationCenterController.java
- src/main/java/com/hyrrapp/modules/company/controller/CompanyBrandingController.java
- src/main/java/com/hyrrapp/modules/company/controller/CompanyDuplicateController.java
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java
- src/main/java/com/hyrrapp/modules/company/controller/CompanyRegistrationController.java
- src/main/java/com/hyrrapp/modules/company/controller/CompanyRegistrationFlowController.java
- src/main/java/com/hyrrapp/modules/company/controller/CompanyTenantController.java
- src/main/java/com/hyrrapp/modules/company/controller/CompanyVerificationController.java
- src/main/java/com/hyrrapp/modules/company/controller/CompanyViewController.java
- src/main/java/com/hyrrapp/modules/company/controller/CompanyWorkProfileController.java
- src/main/java/com/hyrrapp/modules/company/controller/DepartmentController.java
- src/main/java/com/hyrrapp/modules/company/controller/PublicInvitationController.java
- src/main/java/com/hyrrapp/modules/company/controller/RoleActivationController.java
- src/main/java/com/hyrrapp/modules/company/controller/VerificationAuditController.java
- src/main/java/com/hyrrapp/modules/company/controller/VerificationBackgroundJobController.java
- src/main/java/com/hyrrapp/modules/company/controller/VerificationBulkActionController.java
- src/main/java/com/hyrrapp/modules/company/controller/VerificationOperationalHealthController.java
- src/main/java/com/hyrrapp/modules/company/controller/VerificationPermissionController.java
- src/main/java/com/hyrrapp/modules/company/controller/VerificationReportController.java
- src/main/java/com/hyrrapp/modules/company/controller/VerificationSecurityController.java
- src/main/java/com/hyrrapp/modules/company/controller/VerificationSlaController.java
- src/main/java/com/hyrrapp/modules/company/controller/VerificationWorkflowConfigController.java

Services:

- src/main/java/com/hyrrapp/modules/company/security/VerificationSecurityService.java
- src/main/java/com/hyrrapp/modules/company/service/AdminVerificationService.java
- src/main/java/com/hyrrapp/modules/company/service/CompanyAccessPolicyService.java
- src/main/java/com/hyrrapp/modules/company/service/CompanyActivityLogService.java
- src/main/java/com/hyrrapp/modules/company/service/CompanyApprovalService.java
- src/main/java/com/hyrrapp/modules/company/service/CompanyBrandingService.java
- src/main/java/com/hyrrapp/modules/company/service/CompanyBrandingStorageService.java
- src/main/java/com/hyrrapp/modules/company/service/CompanyChangeRequestService.java
- src/main/java/com/hyrrapp/modules/company/service/CompanyContextService.java
- src/main/java/com/hyrrapp/modules/company/service/CompanyDocumentService.java
- src/main/java/com/hyrrapp/modules/company/service/CompanyInvitationService.java
- src/main/java/com/hyrrapp/modules/company/service/CompanyJobService.java
- src/main/java/com/hyrrapp/modules/company/service/CompanyOwnershipTransferService.java
- src/main/java/com/hyrrapp/modules/company/service/CompanyProfileService.java
- src/main/java/com/hyrrapp/modules/company/service/CompanyRegistrationOtpService.java
- src/main/java/com/hyrrapp/modules/company/service/CompanyRegistrationService.java
- src/main/java/com/hyrrapp/modules/company/service/CompanyRegistrationWorkflowService.java
- src/main/java/com/hyrrapp/modules/company/service/CompanyRolePermissionService.java
- src/main/java/com/hyrrapp/modules/company/service/CompanyTeamService.java
- src/main/java/com/hyrrapp/modules/company/service/CompanyTenantService.java
- src/main/java/com/hyrrapp/modules/company/service/CompanyVerificationContractService.java
- src/main/java/com/hyrrapp/modules/company/service/CompanyVerificationNotificationService.java
- src/main/java/com/hyrrapp/modules/company/service/CompanyVerificationStatusSynchronizationService.java
- src/main/java/com/hyrrapp/modules/company/service/CompanyWorkflowEngineService.java
- src/main/java/com/hyrrapp/modules/company/service/CompanyWorkProfileService.java
- src/main/java/com/hyrrapp/modules/company/service/DepartmentService.java
- src/main/java/com/hyrrapp/modules/company/service/DuplicateCompanyDetectorService.java
- src/main/java/com/hyrrapp/modules/company/service/DuplicateInvestigationService.java
- src/main/java/com/hyrrapp/modules/company/service/IdempotencyService.java
- src/main/java/com/hyrrapp/modules/company/service/RiskEvaluationService.java
- src/main/java/com/hyrrapp/modules/company/service/RoleActivationService.java
- src/main/java/com/hyrrapp/modules/company/service/VerificationAuditService.java
- src/main/java/com/hyrrapp/modules/company/service/VerificationBulkActionService.java
- src/main/java/com/hyrrapp/modules/company/service/VerificationCommunicationService.java
- src/main/java/com/hyrrapp/modules/company/service/VerificationDataRetentionService.java

Repositories:

- src/main/java/com/hyrrapp/modules/company/repository/ApiIdempotencyRecordRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/CompanyActivityLogRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/CompanyChangeRequestRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/CompanyDocumentRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/CompanyDuplicateInvestigationRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/CompanyInvitationRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/CompanyMediaRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/CompanyMemberRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/CompanyOnboardingRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/CompanyOwnershipTransferRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/CompanyRegistrationDraftRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/CompanyRegistrationEmailVerificationSessionRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/CompanyRolePermissionRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/CompanyVerificationCaseRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/CompanyVerificationRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/CompanyVerificationSyncEventRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/DepartmentRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/RoleActivationProfileRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/VerificationAuditEventRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/VerificationBackgroundJobRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/VerificationBulkItemResultRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/VerificationBulkOperationRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/VerificationCaseSlaTrackerRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/VerificationChangeRequestRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/VerificationConversationRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/VerificationDocumentRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/VerificationEscalationHistoryRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/VerificationEventRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/VerificationMessageReadStateRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/VerificationMessageRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/VerificationReportExportRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/VerificationReviewRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/VerificationSignalRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/VerificationSlaPolicyRepository.java
- src/main/java/com/hyrrapp/modules/company/repository/VerificationStageRepository.java

Names do not prove call relationships.
