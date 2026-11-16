# billing dependency evidence

Controllers:

- src/main/java/com/hyrrapp/modules/billing/audit/SuperAdminBillingAuditController.java
- src/main/java/com/hyrrapp/modules/billing/cache/SuperAdminCacheController.java
- src/main/java/com/hyrrapp/modules/billing/catalog/SubscriptionFeatureCatalogController.java
- src/main/java/com/hyrrapp/modules/billing/catalog/SubscriptionPublicCatalogController.java
- src/main/java/com/hyrrapp/modules/billing/checkout/CheckoutAdminController.java
- src/main/java/com/hyrrapp/modules/billing/checkout/CheckoutCustomerController.java
- src/main/java/com/hyrrapp/modules/billing/concurrency/SuperAdminConcurrencyDiagnosticsController.java
- src/main/java/com/hyrrapp/modules/billing/contract/controller/EnterpriseContractCustomerController.java
- src/main/java/com/hyrrapp/modules/billing/contract/controller/SuperAdminEnterpriseContractController.java
- src/main/java/com/hyrrapp/modules/billing/controller/BillingAccountController.java
- src/main/java/com/hyrrapp/modules/billing/controller/BillingPermissionCustomerController.java
- src/main/java/com/hyrrapp/modules/billing/controller/CanonicalAdminPlanController.java
- src/main/java/com/hyrrapp/modules/billing/controller/CanonicalPaymentController.java
- src/main/java/com/hyrrapp/modules/billing/controller/CanonicalSubscriptionController.java
- src/main/java/com/hyrrapp/modules/billing/controller/CompanySeatCustomerController.java
- src/main/java/com/hyrrapp/modules/billing/controller/CouponCustomerController.java
- src/main/java/com/hyrrapp/modules/billing/controller/CreditCustomerController.java
- src/main/java/com/hyrrapp/modules/billing/controller/CustomerCheckoutController.java
- src/main/java/com/hyrrapp/modules/billing/controller/CustomerQuotaController.java
- src/main/java/com/hyrrapp/modules/billing/controller/CustomerUsageController.java
- src/main/java/com/hyrrapp/modules/billing/controller/CustomerUsageDashboardController.java
- src/main/java/com/hyrrapp/modules/billing/controller/CustomerUsagePeriodController.java
- src/main/java/com/hyrrapp/modules/billing/controller/DunningAdminController.java
- src/main/java/com/hyrrapp/modules/billing/controller/DunningCustomerController.java
- src/main/java/com/hyrrapp/modules/billing/controller/EntitlementAdminController.java
- src/main/java/com/hyrrapp/modules/billing/controller/EntitlementCustomerController.java
- src/main/java/com/hyrrapp/modules/billing/controller/FeatureRuntimeCustomerController.java
- src/main/java/com/hyrrapp/modules/billing/controller/FinancialLedgerAdminController.java
- src/main/java/com/hyrrapp/modules/billing/controller/InvoiceAdminController.java
- src/main/java/com/hyrrapp/modules/billing/controller/InvoiceCustomerController.java
- src/main/java/com/hyrrapp/modules/billing/controller/PaymentAdminController.java
- src/main/java/com/hyrrapp/modules/billing/controller/PaymentWebhookAdminController.java
- src/main/java/com/hyrrapp/modules/billing/controller/PaymentWebhookController.java
- src/main/java/com/hyrrapp/modules/billing/controller/PlanCapabilityAdminController.java
- src/main/java/com/hyrrapp/modules/billing/controller/PlanCatalogController.java
- src/main/java/com/hyrrapp/modules/billing/controller/ReconciliationAdminController.java
- src/main/java/com/hyrrapp/modules/billing/controller/RecruitmentEntitlementController.java
- src/main/java/com/hyrrapp/modules/billing/controller/RefundAdminController.java
- src/main/java/com/hyrrapp/modules/billing/controller/RefundCustomerController.java
- src/main/java/com/hyrrapp/modules/billing/controller/RenewalAdminController.java

Services:

- src/main/java/com/hyrrapp/modules/billing/audit/AuditIntegrityService.java
- src/main/java/com/hyrrapp/modules/billing/audit/BillingAuditTrailService.java
- src/main/java/com/hyrrapp/modules/billing/cache/SubscriptionCacheService.java
- src/main/java/com/hyrrapp/modules/billing/capability/PlanCapabilityService.java
- src/main/java/com/hyrrapp/modules/billing/capability/UnifiedFeatureAccessService.java
- src/main/java/com/hyrrapp/modules/billing/catalog/SubscriptionFeatureCatalogService.java
- src/main/java/com/hyrrapp/modules/billing/checkout/CheckoutOrchestrationService.java
- src/main/java/com/hyrrapp/modules/billing/concurrency/SubscriptionConcurrencyService.java
- src/main/java/com/hyrrapp/modules/billing/contract/service/EnterpriseContractLifecycleService.java
- src/main/java/com/hyrrapp/modules/billing/contract/service/EnterpriseContractPricingService.java
- src/main/java/com/hyrrapp/modules/billing/contract/service/EnterpriseContractSchedulerService.java
- src/main/java/com/hyrrapp/modules/billing/diagnostics/SubscriptionDiagnosticsService.java
- src/main/java/com/hyrrapp/modules/billing/domain/service/SubscriptionDomainService.java
- src/main/java/com/hyrrapp/modules/billing/dunning/DunningPolicyService.java
- src/main/java/com/hyrrapp/modules/billing/dunning/PaymentRecoveryService.java
- src/main/java/com/hyrrapp/modules/billing/enforcement/security/CrossServiceAuthorizationService.java
- src/main/java/com/hyrrapp/modules/billing/enforcement/service/RecruitmentEntitlementEnforcementService.java
- src/main/java/com/hyrrapp/modules/billing/entitlement/EntitlementEvaluationService.java
- src/main/java/com/hyrrapp/modules/billing/entitlement/EntitlementProvisioningService.java
- src/main/java/com/hyrrapp/modules/billing/entitlement/SubscriptionActivationService.java
- src/main/java/com/hyrrapp/modules/billing/exception/service/SubscriptionExceptionLifecycleService.java
- src/main/java/com/hyrrapp/modules/billing/exception/service/SubscriptionExceptionSchedulerService.java
- src/main/java/com/hyrrapp/modules/billing/exception/service/SubscriptionOverrideEvaluationService.java
- src/main/java/com/hyrrapp/modules/billing/idempotency/IdempotencyFingerprintService.java
- src/main/java/com/hyrrapp/modules/billing/idempotency/IdempotencyService.java
- src/main/java/com/hyrrapp/modules/billing/invoice/service/InvoiceCalculationService.java
- src/main/java/com/hyrrapp/modules/billing/invoice/service/InvoiceDocumentDeliveryService.java
- src/main/java/com/hyrrapp/modules/billing/invoice/service/InvoiceDocumentManagementService.java
- src/main/java/com/hyrrapp/modules/billing/invoice/service/InvoiceNumberGeneratorService.java
- src/main/java/com/hyrrapp/modules/billing/invoice/service/InvoiceOrchestrationService.java
- src/main/java/com/hyrrapp/modules/billing/invoice/service/InvoiceSnapshotService.java
- src/main/java/com/hyrrapp/modules/billing/invoice/service/InvoiceStorageService.java
- src/main/java/com/hyrrapp/modules/billing/invoice/service/LocalFileSystemInvoiceStorageService.java
- src/main/java/com/hyrrapp/modules/billing/ledger/service/CreditBalanceService.java
- src/main/java/com/hyrrapp/modules/billing/ledger/service/FinancialAdjustmentService.java

Runtime dependencies require configuration/call-path review.
