# Employee and candidate referrals audit

**Capability:** `referral`  
**Static status:** source/UI/test inventory captured; production behavior **UNVERIFIED**.  
**Core source path:** `src/main/java/com/hyrrapp/modules/referral/`  
**Feature documentation:** [Overview](../../features/referral/overview.md) | [Flow](../../features/referral/flow.md) | [Backend](../../features/referral/backend.md) | [UI](../../features/referral/ui.md) | [Contracts/security/data](../../features/referral/contracts-security-data.md)

## Current state and evidence

`src/main/java/com/hyrrapp/modules/referral/` contains **1367 Java files**. Source presence is not runtime activation. Matching local core test files: **207**. Counts are files, not test methods, passing checks, or runtime routes.

The current diagram is the feature guide's documented flow. Treat it as a hypothesis to check against the actual controller, service, repository, frontend caller, tests, and enabled deployment profile.

## Current documented flow

**Primary user action:** Referrer shares a candidate/job and outcomes are attributed.

````mermaid
sequenceDiagram
    actor Caller as User or triggering process
    participant UI as Feature UI or API client
    participant Client as Feature request client
    participant Entry as ReferralTokenController
    participant Guard as Validation and access policy
    participant Logic as ReferralTokenServiceImpl
    participant Store as ReferralTokenRepository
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

- `frontend/app/user/referral-center/referral-center.js`
- `frontend/app/admin/referral/velocity.js`
- `frontend/app/admin/referral/velocity.html`
- `frontend/app/admin/referral/velocity.css`
- `frontend/app/admin/referral/velocity.api.js`
- `frontend/app/admin/referral/schema.js`

### Local core test source files

- `src/test/java/com/hyrrapp/modules/referral/budget/BudgetConsumptionAndLimitControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/budget/BudgetConsumptionAndLimitServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/budget/CampaignBudgetReservationControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/budget/CampaignBudgetReservationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/budget/ReferralFinancialConcurrencyAndLockingTest.java`
- `src/test/java/com/hyrrapp/modules/referral/budget/ReferralFinancialConcurrencyControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/compensation/ReferralRewardCompensationControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/compensation/ReferralRewardCompensationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/consent/controller/ReferralCandidateConsentControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/consent/controller/ReferralVerificationEvidenceControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/consent/service/CandidateConsentServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/consent/service/EmploymentVerificationEvidenceServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/controller/CandidateReferralCenterControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/controller/ReferralAdminControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/controller/ReferralApiControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/controller/ReferralApplicationLinkingAdminControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/controller/ReferralApplicationLinkingControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/controller/ReferralAttributionConflictControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/controller/ReferralAttributionControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/controller/ReferralAuditControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/controller/ReferralBountyRuleControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/controller/ReferralBudgetAnalyticsControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/controller/ReferralCampaignControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/controller/ReferralCampaignJobControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/controller/ReferralConfigurationControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/controller/ReferralDataIntegrityControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/controller/ReferralDomainControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/controller/ReferralEligibilityPolicyControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/controller/ReferralExceptionHandlerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/controller/ReferralIdentityRelationshipControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/controller/ReferralLifecycleAdminControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/controller/ReferralLifecycleControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/controller/ReferralPermissionControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/controller/ReferralPipelineControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/controller/ReferralResumeCompletenessControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/controller/ReferralResumeCompletenessPolicyControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/controller/ReferralResumeIntelligenceControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/controller/ReferralRiskAssessmentControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/controller/ReferralSchemaControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/controller/ReferralSharingControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/controller/ReferralTenantIsolationControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/controller/ReferralTokenControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/credits/controller/CandidateCreditsWalletControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/credits/controller/HirrCreditLedgerControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/credits/controller/HirrCreditLifecycleControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/credits/controller/HirrCreditReservationControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/credits/controller/HirrCreditsDomainControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/credits/controller/HirrCreditWalletControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/credits/controller/ReferralCreditAwardIntegrationControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/credits/controller/ReferralCreditAwardWorkflowControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/credits/controller/ReferralCreditMigrationControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/credits/service/CandidateCreditsWalletServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/credits/service/HirrCreditAddonRedemptionServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/credits/service/HirrCreditHistoryAndStatementServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/credits/service/HirrCreditLedgerServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/credits/service/HirrCreditLifecycleServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/credits/service/HirrCreditPricingPolicyServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/credits/service/HirrCreditRecruitmentFeatureServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/credits/service/HirrCreditRedemptionRecoveryAndReconciliationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/credits/service/HirrCreditRefundAndReversalPolicyServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/credits/service/HirrCreditReservationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/credits/service/HirrCreditResumeOperationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/credits/service/HirrCreditsDomainRuleServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/credits/service/HirrCreditSubscriptionRedemptionServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/credits/service/HirrCreditWalletServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/credits/service/ReferralCreditAwardIntegrationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/credits/service/ReferralCreditAwardIssuanceServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/credits/service/ReferralCreditMigrationVerificationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/currency/CurrencyPrecisionControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/currency/CurrencyPrecisionServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/currency/MoneyTest.java`
- `src/test/java/com/hyrrapp/modules/referral/dispute/controller/CompanyReferralDisputeControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/dispute/controller/ReferralDisputeCandidateControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/dispute/controller/SuperAdminReferralDisputeControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/dispute/service/ReferralCreditAdjustmentServiceImplTest.java`
- `src/test/java/com/hyrrapp/modules/referral/dispute/service/ReferralCreditAdjustmentSoDTest.java`
- `src/test/java/com/hyrrapp/modules/referral/dispute/service/ReferralDisputeServiceImplTest.java`
- `src/test/java/com/hyrrapp/modules/referral/distribution/PlatformCommissionDistributionControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/distribution/PlatformCommissionDistributionServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/escrow/ReferralRewardEscrowControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/escrow/ReferralRewardEscrowServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/event/RecruitmentEventAdminControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/event/RecruitmentEventProcessingServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/funding/CompanyReferralFundingControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/funding/CompanyReferralFundingServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/hiring/controller/ReferralHiringVerificationControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/hiring/service/HiringOutcomeVerificationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/interviewreward/controller/ReferralInterviewRewardControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/interviewreward/service/InterviewMicroRewardEligibilityServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/ledger/controller/ReferralLedgerAccountControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/ledger/controller/ReferralLedgerControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/ledger/period/controller/ReferralFinancialPeriodControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/ledger/period/service/ReferralFinancialPeriodServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/ledger/reconciliation/controller/ReferralLedgerReconciliationControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/ledger/reconciliation/service/ReferralLedgerReconciliationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/ledger/service/ReferralLedgerAccountServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/ledger/service/ReferralLedgerPostingInvariantsTest.java`
- `src/test/java/com/hyrrapp/modules/referral/ledger/service/ReferralLedgerServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/maturation/ReferralRewardMaturationControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/maturation/ReferralRewardMaturationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/notification/ReferralNotificationCatalogTest.java`
- `src/test/java/com/hyrrapp/modules/referral/notification/ReferralNotificationControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/notification/ReferralNotificationDeliveryServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/notification/ReferralNotificationPrivacyAndIdempotencyTest.java`
- `src/test/java/com/hyrrapp/modules/referral/notification/SuperAdminReferralNotificationControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/outbox/ReferralConsumerIdempotencyTest.java`
- `src/test/java/com/hyrrapp/modules/referral/outbox/ReferralCreditLedgerIntegrityOutboxTest.java`
- `src/test/java/com/hyrrapp/modules/referral/outbox/ReferralOutboxRecoveryServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/outbox/ReferralTransactionalOutboxServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/outbox/SuperAdminReferralOutboxControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/outcome/controller/ReferralRecruitmentOutcomeControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/outcome/service/RecruitmentOutcomeManagementServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/policy/BountyPolicyCalculationControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/policy/BountyRewardCalculationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/privacy/ReferralDataClassificationTest.java`
- `src/test/java/com/hyrrapp/modules/referral/privacy/ReferralFinancialAndPrivacyIntegrityTest.java`
- `src/test/java/com/hyrrapp/modules/referral/privacy/ReferralPrivacyCandidateControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/privacy/ReferralPrivacyServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/privacy/SuperAdminReferralPrivacyControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/reconciliation/BudgetReconciliationControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/reconciliation/BudgetReconciliationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/recovery/CampaignSuspensionAndRecoveryControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/recovery/service/CampaignSuspensionAndRecoveryServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/scheduler/ReferralLinkExpirationSchedulerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/security/ReferralApiAuthorizationSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/referral/security/ReferralRateLimitingSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/referral/security/ReferralSecurityInputValidatorTest.java`
- `src/test/java/com/hyrrapp/modules/referral/security/ReferralSecurityIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/referral/security/SecureReferralTokenGeneratorTest.java`
- `src/test/java/com/hyrrapp/modules/referral/service/CandidateReferralDashboardServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/service/CandidateReferralProgressServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/service/CandidateReferralSharingServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/service/ReferralApiMetadataServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/service/ReferralApplicationLinkingServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/service/ReferralAttributionConflictServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/service/ReferralAttributionServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/service/ReferralAuditServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/service/ReferralAuthorizationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/service/ReferralBountyRuleServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/service/ReferralBudgetAnalyticsServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/service/ReferralCampaignJobServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/service/ReferralCampaignLifecycleServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/service/ReferralConfigurationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/service/ReferralDataIntegrityServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/service/ReferralDomainValidationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/service/ReferralEligibilityPolicyServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/service/ReferralIdentityRelationshipServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/service/ReferralLifecycleServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/service/ReferralPipelineServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/service/ReferralReadinessServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/service/ReferralResumeCompletenessServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/service/ReferralResumeIntelligenceServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/service/ReferralRiskAssessmentServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/service/ReferralSchemaReadinessServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/service/ReferralSharingServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/service/ReferralTenantIsolationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/service/ReferralTokenLifecycleTest.java`
- `src/test/java/com/hyrrapp/modules/referral/service/ReferralTokenServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/superadmin/analytics/controller/CompanyReferralAnalyticsControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/superadmin/analytics/controller/SuperAdminReferralAnalyticsControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/superadmin/analytics/service/ReferralPerformanceAnalyticsServiceImplTest.java`
- `src/test/java/com/hyrrapp/modules/referral/superadmin/audit/controller/CompanyReferralAuditControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/superadmin/audit/controller/SuperAdminReferralAuditExplorerControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/superadmin/audit/service/impl/ReferralAuditExplorerServiceImplTest.java`
- `src/test/java/com/hyrrapp/modules/referral/superadmin/audit/util/CsvComplianceExportUtilTest.java`
- `src/test/java/com/hyrrapp/modules/referral/superadmin/controller/SuperAdminReferralCommandCenterControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/superadmin/financial/controller/SuperAdminReferralFinancialControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/superadmin/financial/service/SuperAdminReferralFinancialServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/superadmin/fraud/controller/SuperAdminReferralFraudInvestigationControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/superadmin/fraud/service/SuperAdminReferralFraudInvestigationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/superadmin/governance/dualcontrol/controller/CompanyDualControlApprovalControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/superadmin/governance/dualcontrol/controller/SuperAdminDualControlApprovalControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/superadmin/governance/dualcontrol/service/impl/PrivilegedActionApprovalServiceImplTest.java`
- `src/test/java/com/hyrrapp/modules/referral/superadmin/killswitch/controller/SuperAdminReferralEmergencyControlControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/superadmin/killswitch/service/SuperAdminReferralEmergencyControlServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/superadmin/policy/controller/SuperAdminReferralPolicyControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/superadmin/policy/service/SuperAdminReferralPolicyServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/superadmin/service/SuperAdminReferralCommandCenterServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/tax/controller/ReferralTaxComplianceControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/tax/service/ReferralTaxComplianceServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/testing/module100/ReferralFraudEndToEndScenariosTest.java`
- `src/test/java/com/hyrrapp/modules/referral/testing/module100/ReferralFraudPreIssuanceIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/referral/testing/module100/ReferralFraudRiskEvaluationEngineTest.java`
- `src/test/java/com/hyrrapp/modules/referral/testing/module100/ReferralFraudSecurityAndTenantIsolationTest.java`
- `src/test/java/com/hyrrapp/modules/referral/testing/module97/ReferralConcurrencyAndRaceConditionTest.java`
- `src/test/java/com/hyrrapp/modules/referral/testing/module97/ReferralCreditLedgerIntegrityTest.java`
- `src/test/java/com/hyrrapp/modules/referral/testing/module97/ReferralFinancialPerformanceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/testing/module97/ReferralPostgreSQLIntegrityIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/referral/testing/module97/ReferralSecurityAndTenantIsolationSuiteTest.java`
- `src/test/java/com/hyrrapp/modules/referral/testing/module98/ReferralFinancialReconciliationEndToEndScenariosTest.java`
- `src/test/java/com/hyrrapp/modules/referral/testing/module98/ReferralFinancialReconciliationEngineTest.java`
- `src/test/java/com/hyrrapp/modules/referral/testing/module98/ReferralReconciliationPostgreSQLIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/referral/testing/module98/ReferralReconciliationSecurityAndTenantIsolationTest.java`
- `src/test/java/com/hyrrapp/modules/referral/testing/module99/ReferralDisasterRecoveryAndRestoreTest.java`
- `src/test/java/com/hyrrapp/modules/referral/testing/module99/ReferralProductionConfigurationSafetyTest.java`
- `src/test/java/com/hyrrapp/modules/referral/testing/module99/ReferralProductionDeploymentSmokeTest.java`
- `src/test/java/com/hyrrapp/modules/referral/testing/module99/ReferralProductionObservabilityAndHealthTest.java`
- `src/test/java/com/hyrrapp/modules/referral/testing/ReferralCreditRedemptionIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/referral/testing/ReferralDomainLifecycleIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/referral/testing/ReferralEndToEndLifecycleJourneysTest.java`
- `src/test/java/com/hyrrapp/modules/referral/testing/ReferralFinancialLedgerInvariantsIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/referral/testing/ReferralOutboxAndWorkerCoordinationIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/referral/testing/ReferralSecurityAndTenantIsolationIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/referral/workers/CreditLifecycleWorkerConcurrencyAndLedgerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/workers/ReliableCreditLifecycleWorkerServiceTest.java`
- `src/test/java/com/hyrrapp/modules/referral/workers/SuperAdminWorkerCoordinationControllerTest.java`
- `src/test/java/com/hyrrapp/modules/referral/workers/WorkerLeaseCoordinatorTest.java`

### Filename-matched frontend test source files

- `frontend/tests/company-referral-budget-analytics.test.mjs`
- `frontend/tests/recruiter-referral-pipeline.test.mjs`
- `frontend/tests/recruiter-referral-workspace.test.mjs`
- `frontend/tests/referral-accessibility-localization.test.mjs`
- `frontend/tests/referral-anomaly.test.mjs`
- `frontend/tests/referral-api-architecture.test.mjs`
- `frontend/tests/referral-application-linking.test.mjs`
- `frontend/tests/referral-architecture-readiness.test.mjs`
- `frontend/tests/referral-attribution.test.mjs`
- `frontend/tests/referral-audit-history.test.mjs`
- `frontend/tests/referral-bounty-rules.test.mjs`
- `frontend/tests/referral-campaign-jobs.test.mjs`
- `frontend/tests/referral-campaign-lifecycle.test.mjs`
- `frontend/tests/referral-configuration.test.mjs`
- `frontend/tests/referral-conflict.test.mjs`
- `frontend/tests/referral-consent-evidence.test.mjs`
- `frontend/tests/referral-credits-transformation.test.mjs`
- `frontend/tests/referral-data-integrity.test.mjs`
- `frontend/tests/referral-domain-rules.test.mjs`
- `frontend/tests/referral-duplicates.test.mjs`
- `frontend/tests/referral-email-screening.test.mjs`
- `frontend/tests/referral-fraud-governance.test.mjs`
- `frontend/tests/referral-fraud-rings.test.mjs`
- `frontend/tests/referral-hiring.test.mjs`
- `frontend/tests/referral-identity.test.mjs`
- `frontend/tests/referral-interview-rewards.test.mjs`
- `frontend/tests/referral-lifecycle.test.mjs`
- `frontend/tests/referral-link-distribution.test.mjs`
- `frontend/tests/referral-link-lifecycle.test.mjs`
- `frontend/tests/referral-outcomes.test.mjs`
- `frontend/tests/referral-policy.test.mjs`
- `frontend/tests/referral-rbac-permissions.test.mjs`
- `frontend/tests/referral-resume-completeness.test.mjs`
- `frontend/tests/referral-resume-intelligence.test.mjs`
- `frontend/tests/referral-review-queue.test.mjs`
- `frontend/tests/referral-risk.test.mjs`
- `frontend/tests/referral-schema-migration.test.mjs`
- `frontend/tests/referral-tenant-isolation.test.mjs`
- `frontend/tests/referral-tokens.test.mjs`
- `frontend/tests/referral-velocity.test.mjs`
- `frontend/tests/superadmin-referral-command-center.test.mjs`
- `frontend/tests/superadmin-referral-financial.test.mjs`
- `frontend/tests/superadmin-referral-fraud-investigation.test.mjs`
- `frontend/tests/superadmin-referral-killswitch.test.mjs`
- `frontend/tests/superadmin-referral-policy.test.mjs`

## Improved enterprise flow

**Target:** Require candidate sharing consent; scope/expire/revoke tokens; prevent abuse/self-referral; reconcile reward ledger and reversals; audit campaign budget and tenant scope.

````mermaid
flowchart LR
    Actor[Authorized user / trusted event] --> UI[Accessible UI with explicit state]
    UI --> API[Validated Employee and candidate referrals command/query]
    API --> Auth[Identity, tenant, permission and consent]
    Auth --> Rules[Versioned Employee and candidate referrals rules and idempotency]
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

- Require candidate sharing consent; scope/expire/revoke tokens; prevent abuse/self-referral; reconcile reward ledger and reversals; audit campaign budget and tenant scope.
- Test this as a complete journey, including valid, invalid, denied, empty, concurrent, retry, provider outage, and persisted-success outcomes where applicable.
- Record the owning team, data classification, tenant scope, retention/deletion, API/event compatibility, alert/runbook, migration/rollback, and accessible UI acceptance.

## Acceptance gate

Close only when source-to-UI behavior matches the contract; role, tenant, duplicate, concurrency, and failure cases have reproducible evidence; data/migration behavior is safe; and the capability is routed in the selected production profile. Use [platform readiness](../platform-readiness.md) for shared controls.
