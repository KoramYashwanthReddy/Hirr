# Referral backend

## Implementation inventory

The core package contains **1367 Java source files**. This inventory is generated from the current source tree and should be refreshed when ownership changes.

### Controllers

- `BountyPolicyCalculationController.java`
- `BudgetConsumptionAndLimitController.java`
- `BudgetReconciliationController.java`
- `CampaignBudgetReservationController.java`
- `CampaignSuspensionAndRecoveryController.java`
- `CandidateReferralCenterController.java`
- `CompanyDualControlApprovalController.java`
- `CompanyReferralAnalyticsController.java`
- `CompanyReferralAuditController.java`
- `CompanyReferralDisputeController.java`
- `CompanyReferralFundingController.java`
- `CurrencyPrecisionController.java`
- `HirrCreditAddonRedemptionController.java`
- `HirrCreditHistoryAndStatementController.java`
- `HirrCreditLedgerController.java`
- `HirrCreditLifecycleController.java`
- `HirrCreditPricingPolicyController.java`
- `HirrCreditRecruitmentFeatureController.java`
- `HirrCreditRedemptionRecoveryAndReconciliationController.java`
- `HirrCreditRefundAndReversalController.java`
- `HirrCreditReservationController.java`
- `HirrCreditResumeOperationController.java`
- `HirrCreditsDomainController.java`
- `HirrCreditSubscriptionRedemptionController.java`
- `HirrCreditWalletController.java`
- `PlatformCommissionDistributionController.java`
- `RecruitmentEventAdminController.java`
- `ReferralAdminController.java`
- `ReferralApiController.java`
- `ReferralApplicationLinkingAdminController.java`
- `ReferralApplicationLinkingController.java`
- `ReferralAttributionConflictController.java`
- `ReferralAttributionController.java`
- `ReferralAuditController.java`
- `ReferralBountyRuleController.java`
- `ReferralBudgetAnalyticsController.java`
- `ReferralCampaignController.java`
- `ReferralCampaignJobController.java`
- `ReferralCandidateConsentController.java`
- `ReferralConfigurationController.java`
- `ReferralCreditAwardIntegrationController.java`
- `ReferralCreditAwardWorkflowController.java`
- `ReferralCreditMigrationController.java`
- `ReferralDataIntegrityController.java`
- `ReferralDisputeCandidateController.java`
- `ReferralDomainController.java`
- `ReferralEligibilityPolicyController.java`
- `ReferralFinancialConcurrencyController.java`
- `ReferralFinancialPeriodController.java`
- `ReferralHiringVerificationAdminController.java`
- `ReferralHiringVerificationController.java`
- `ReferralIdentityRelationshipController.java`
- `ReferralInterviewRewardAdminController.java`
- `ReferralInterviewRewardController.java`
- `ReferralLedgerAccountController.java`
- `ReferralLedgerController.java`
- `ReferralLedgerReconciliationController.java`
- `ReferralLifecycleAdminController.java`
- `ReferralLifecycleController.java`
- `ReferralNotificationController.java`
- `ReferralPermissionController.java`
- `ReferralPipelineController.java`
- `ReferralPrivacyCandidateController.java`
- `ReferralRecruitmentOutcomeAdminController.java`
- `ReferralRecruitmentOutcomeController.java`
- `ReferralResumeCompletenessController.java`
- `ReferralResumeCompletenessPolicyController.java`
- `ReferralResumeIntelligenceController.java`
- `ReferralRewardCompensationController.java`
- `ReferralRewardEscrowController.java`
- `ReferralRewardMaturationController.java`
- `ReferralRiskAssessmentController.java`
- `ReferralSchemaController.java`
- `ReferralSharingController.java`
- `ReferralTaxComplianceController.java`
- `ReferralTenantIsolationController.java`
- `ReferralTokenController.java`
- `ReferralVerificationEvidenceAdminController.java`
- `ReferralVerificationEvidenceController.java`
- `SuperAdminDualControlApprovalController.java`
- `SuperAdminReferralAnalyticsController.java`
- `SuperAdminReferralAuditExplorerController.java`
- `SuperAdminReferralCommandCenterController.java`
- `SuperAdminReferralDisputeController.java`
- `SuperAdminReferralEmergencyControlController.java`
- `SuperAdminReferralFinancialController.java`
- `SuperAdminReferralFraudInvestigationController.java`
- `SuperAdminReferralNotificationController.java`
- `SuperAdminReferralOutboxController.java`
- `SuperAdminReferralPolicyController.java`
- `SuperAdminReferralPrivacyController.java`
- `SuperAdminWorkerCoordinationController.java`

### Service and use-case types

- `BountyRewardCalculationService.java`
- `BudgetConsumptionAndLimitService.java`
- `BudgetReconciliationService.java`
- `CampaignBudgetReservationService.java`
- `CampaignSuspensionAndRecoveryService.java`
- `CandidateConsentService.java`
- `CandidateReferralDashboardService.java`
- `CandidateReferralProgressService.java`
- `CandidateReferralSharingService.java`
- `CompanyReferralFundingService.java`
- `CurrencyPrecisionService.java`
- `EmploymentVerificationEvidenceService.java`
- `GlobalReferralPolicyService.java`
- `HiringOutcomeVerificationService.java`
- `HirrCreditAddonRedemptionService.java`
- `HirrCreditHistoryAndStatementService.java`
- `HirrCreditLedgerService.java`
- `HirrCreditLifecycleService.java`
- `HirrCreditPricingPolicyService.java`
- `HirrCreditRecruitmentFeatureService.java`
- `HirrCreditRedemptionRecoveryAndReconciliationService.java`
- `HirrCreditRefundAndReversalPolicyService.java`
- `HirrCreditReservationService.java`
- `HirrCreditResumeOperationService.java`
- `HirrCreditsDomainRuleService.java`
- `HirrCreditSubscriptionRedemptionService.java`
- `HirrCreditWalletService.java`
- `InterviewMicroRewardEligibilityService.java`
- `PlatformCommissionDistributionService.java`
- `PrivilegedActionApprovalService.java`

### Persistence types

- `BountyPolicyAuditLogEntity.java`
- `BountyPolicyAuditLogRepository.java`
- `BountyPolicyEntity.java`
- `BountyPolicyRepository.java`
- `BountyPolicyVersionEntity.java`
- `BountyPolicyVersionRepository.java`
- `BountyTierDefinitionEntity.java`
- `BountyTierDefinitionRepository.java`
- `CampaignBountyReservationEntity.java`
- `CampaignBountyReservationRepository.java`
- `CampaignBudgetAllocationEntity.java`
- `CampaignBudgetAllocationRepository.java`
- `CampaignBudgetAuditLogEntity.java`
- `CampaignBudgetAuditLogRepository.java`
- `CampaignBudgetRecoveryEntity.java`
- `CampaignBudgetRecoveryRepository.java`
- `CampaignReferralBudgetEntity.java`
- `CampaignReferralBudgetRepository.java`
- `CommissionPolicyEntity.java`
- `CommissionPolicyRepository.java`
- `CommissionPolicyVersionEntity.java`
- `CommissionPolicyVersionRepository.java`
- `CompanyReferralBalanceAuditLogEntity.java`
- `CompanyReferralBalanceAuditLogRepository.java`
- `CompanyReferralFundingAccountEntity.java`
- `CompanyReferralFundingAccountRepository.java`
- `CompanyReferralFundingIdempotencyEntity.java`
- `CompanyReferralFundingIdempotencyRepository.java`
- `CompanyReferralFundingTransactionEntity.java`
- `CompanyReferralFundingTransactionRepository.java`

## Tests

207 test source files were found under the matching core test package.

Keep domain rules in services/use cases, request validation in DTOs, and authorization/tenant predicates at the service and data access boundary. Avoid cross-domain repository writes that bypass the owning domain.

## Source of truth

Review src/main/java/com/hyrrapp/modules/referral/ alongside src/test/java/, the active application configuration, and the applicable database migration. This inventory does not guarantee that every listed class is active at runtime.

## Request-to-data flow

```mermaid
sequenceDiagram
    actor Caller
    participant Entry as ReferralTokenController
    participant Guard as Validation and authorization
    participant UseCase as ReferralTokenServiceImpl
    participant Store as ReferralTokenRepository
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

**Source path:** `src/main/java/com/hyrrapp/modules/referral/`. Primary classes: `ReferralTokenController`, `ReferralTokenServiceImpl`, `ReferralTokenRepository`, and `ReferralToken`.

### Handoffs

  - `HirrCreditLifecycleServiceImpl.java`
  - `HirrCreditReservationServiceImpl.java`

Confirm the concrete method, transaction boundary, repository predicate, and event/provider behavior before changing implementation. Read and write paths can have different controllers and authorization policies.

