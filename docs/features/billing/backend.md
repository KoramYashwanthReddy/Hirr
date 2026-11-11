# Billing backend

## Implementation inventory

The core package contains **1117 Java source files**. This inventory is generated from the current source tree and should be refreshed when ownership changes.

### Controllers

- `BillingAccountController.java`
- `BillingObservabilityController.java`
- `BillingPermissionCustomerController.java`
- `CanonicalAdminPlanController.java`
- `CanonicalPaymentController.java`
- `CanonicalSubscriptionController.java`
- `CheckoutAdminController.java`
- `CheckoutCustomerController.java`
- `CompanySeatCustomerController.java`
- `CouponCustomerController.java`
- `CreditCustomerController.java`
- `CustomerCheckoutController.java`
- `CustomerQuotaController.java`
- `CustomerUsageController.java`
- `CustomerUsageDashboardController.java`
- `CustomerUsagePeriodController.java`
- `DunningAdminController.java`
- `DunningCustomerController.java`
- `EnterpriseContractCustomerController.java`
- `EntitlementAdminController.java`
- `EntitlementCustomerController.java`
- `FeatureMatrixController.java`
- `FeatureRuntimeCustomerController.java`
- `FinancialLedgerAdminController.java`
- `InvoiceAdminController.java`
- `InvoiceCustomerController.java`
- `OperationStatusController.java`
- `OrganizationBillingCustomerController.java`
- `PaymentAdminController.java`
- `PaymentIdempotencyAdminController.java`
- `PaymentWebhookAdminController.java`
- `PaymentWebhookController.java`
- `PlanCapabilityAdminController.java`
- `PlanCatalogController.java`
- `ReconciliationAdminController.java`
- `RecruitmentEntitlementController.java`
- `RecruitmentEntitlementEnforcementController.java`
- `RefundAdminController.java`
- `RefundCustomerController.java`
- `RenewalAdminController.java`
- `RenewalCustomerController.java`
- `SubscriptionExceptionCustomerController.java`
- `SubscriptionFeatureCatalogController.java`
- `SubscriptionLifecycleAdminController.java`
- `SubscriptionLifecycleCustomerController.java`
- `SubscriptionPlanChangeController.java`
- `SubscriptionPolicyController.java`
- `SubscriptionPublicCatalogController.java`
- `SubscriptionReconciliationController.java`
- `SubscriptionScheduleController.java`
- `SubscriptionTrialController.java`
- `SuperAdminAuthorizationAuditController.java`
- `SuperAdminBillingAuditController.java`
- `SuperAdminBillingPermissionController.java`
- `SuperAdminBillingSecurityIncidentController.java`
- `SuperAdminCacheController.java`
- `SuperAdminConcurrencyDiagnosticsController.java`
- `SuperAdminEnterpriseContractController.java`
- `SuperAdminOrganizationBillingController.java`
- `SuperAdminPlanBuilderController.java`
- `SuperAdminQuotaController.java`
- `SuperAdminRiskController.java`
- `SuperAdminSeatController.java`
- `SuperAdminSecretsController.java`
- `SuperAdminSubscriptionDiagnosticsController.java`
- `SuperAdminSubscriptionExceptionController.java`
- `SuperAdminUsageController.java`
- `SuperAdminUsagePeriodController.java`
- `TaxAdminController.java`
- `TaxCustomerController.java`
- `TransactionCustomerController.java`
- `WorkspaceUsageController.java`

### Service and use-case types

- `AuditIntegrityService.java`
- `BillingAccountService.java`
- `BillingAlertService.java`
- `BillingAnalyticsService.java`
- `BillingAuditTrailService.java`
- `BillingDataReencryptionService.java`
- `BillingDataRetentionService.java`
- `BillingNotificationService.java`
- `BillingPermissionService.java`
- `BillingRestrictionService.java`
- `BillingSecurityAuditService.java`
- `BillingSecurityIncidentService.java`
- `BillingTransactionalOutboxService.java`
- `CanonicalBillingDatabaseMigrationService.java`
- `CheckoutOrchestrationService.java`
- `CompanySeatService.java`
- `ControlledPlanPublishingService.java`
- `CouponService.java`
- `CreditBalanceService.java`
- `CrossServiceAuthorizationService.java`
- `DataProtectionEncryptionService.java`
- `DiscrepancyDetectionService.java`
- `DunningPolicyService.java`
- `DynamicPlanBuilderService.java`
- `EnterpriseContractLifecycleService.java`
- `EnterpriseContractPricingService.java`
- `EnterpriseContractSchedulerService.java`
- `EntitlementEvaluationService.java`
- `EntitlementProvisioningService.java`
- `EntitlementService.java`

### Persistence types

- `AccountCreditBalanceEntity.java`
- `AccountCreditBalanceRepository.java`
- `AddonProductEntity.java`
- `AddonProductRepository.java`
- `AddonPurchaseEntity.java`
- `AddonPurchaseRepository.java`
- `AuditIntegrityRunEntity.java`
- `AuditIntegrityRunRepository.java`
- `BillingAccountEntity.java`
- `BillingAccountRepository.java`
- `BillingAuditLogEntity.java`
- `BillingAuditLogRepository.java`
- `BillingFeatureAuditEventEntity.java`
- `BillingFeatureAuditEventRepository.java`
- `BillingIdempotencyEntity.java`
- `BillingIdempotencyRepository.java`
- `BillingOwnershipTransferEntity.java`
- `BillingOwnershipTransferRepository.java`
- `BillingPermissionAssignmentEntity.java`
- `BillingPermissionAssignmentRepository.java`
- `BillingPermissionAuditLogEntity.java`
- `BillingPermissionAuditLogRepository.java`
- `BillingSecurityAuthorizationAuditEntity.java`
- `BillingSecurityAuthorizationAuditRepository.java`
- `BillingSecurityIncidentEntity.java`
- `BillingSecurityIncidentRepository.java`
- `BillingSettingEntity.java`
- `BillingSettingRepository.java`
- `BillingTemporaryRestrictionEntity.java`
- `BillingTemporaryRestrictionRepository.java`

## Tests

133 test source files were found under the matching core test package.

Keep domain rules in services/use cases, request validation in DTOs, and authorization/tenant predicates at the service and data access boundary. Avoid cross-domain repository writes that bypass the owning domain.

## Source of truth

Review src/main/java/com/hyrrapp/modules/billing/ alongside src/test/java/, the active application configuration, and the applicable database migration. This inventory does not guarantee that every listed class is active at runtime.

## Request-to-data flow

```mermaid
sequenceDiagram
    actor Caller
    participant Entry as CustomerCheckoutController
    participant Guard as Validation and authorization
    participant UseCase as PaymentOrchestrationServiceImpl
    participant Store as PaymentTransactionRepository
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

**Source path:** `src/main/java/com/hyrrapp/modules/billing/`. Primary classes: `CustomerCheckoutController`, `PaymentOrchestrationServiceImpl`, `PaymentTransactionRepository`, and `Subscription`.

### Handoffs

  - `PaymentOrchestrationServiceImpl.java`
  - `DiscrepancyDetectionServiceImpl.java`
  - `DunningCustomerController.java`
  - `PaymentOrchestrationServiceImpl.java`
  - `PaymentOrderRequest.java`
  - `PaymentOrderResult.java`

Confirm the concrete method, transaction boundary, repository predicate, and event/provider behavior before changing implementation. Read and write paths can have different controllers and authorization policies.

## Global search billing results

The global search billing category pages matching plan rows and selects subscription search results through a joined subscription/plan/company projection. This replaces full table materialization and per-subscription plan/company lookups.

