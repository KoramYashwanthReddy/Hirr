# Billing and entitlements audit

**Capability:** `billing`  
**Static status:** source/UI/test inventory captured; production behavior **UNVERIFIED**.  
**Core source path:** `src/main/java/com/hyrrapp/modules/billing/`  
**Feature documentation:** [Overview](../../features/billing/overview.md) | [Flow](../../features/billing/flow.md) | [Backend](../../features/billing/backend.md) | [UI](../../features/billing/ui.md) | [Contracts/security/data](../../features/billing/contracts-security-data.md)

## Current state and evidence

`src/main/java/com/hyrrapp/modules/billing/` contains **1117 Java files**. Source presence is not runtime activation. Matching local core test files: **133**. Counts are files, not test methods, passing checks, or runtime routes.

The current diagram is the feature guide's documented flow. Treat it as a hypothesis to check against the actual controller, service, repository, frontend caller, tests, and enabled deployment profile.

## Current documented flow

**Primary user action:** Tenant purchases or changes a plan and provider state is reconciled.

````mermaid
sequenceDiagram
    actor Caller as User or triggering process
    participant UI as Feature UI or API client
    participant Client as Feature request client
    participant Entry as CustomerCheckoutController
    participant Guard as Validation and access policy
    participant Logic as PaymentOrchestrationServiceImpl
    participant Store as PaymentTransactionRepository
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

- `frontend/app/user/subscription/subscription.js`
- `frontend/app/user/billing/index.html`
- `frontend/app/user/billing/billing.js`
- `frontend/app/user/billing/billing.css`
- `frontend/app/user/billing/billing.api.js`
- `frontend/app/user/subscription/subscription.css`

### Local core test source files

- `src/test/java/com/hyrrapp/modules/billing/AdvancedPricingTest.java`
- `src/test/java/com/hyrrapp/modules/billing/AllRolesPremiumAndProFeatureMatrixTest.java`
- `src/test/java/com/hyrrapp/modules/billing/AutomatedRenewalAndRecurringPaymentSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/BackgroundJobSchedulingAndRetryOrchestrationSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/BillingAccountOwnershipTest.java`
- `src/test/java/com/hyrrapp/modules/billing/BillingAnalyticsTest.java`
- `src/test/java/com/hyrrapp/modules/billing/BillingAuditTrailAndAccountabilitySecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/BillingNotificationTest.java`
- `src/test/java/com/hyrrapp/modules/billing/BillingPermissionsAndDelegatedAdministrationSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/BillingSecurityAuditTest.java`
- `src/test/java/com/hyrrapp/modules/billing/BillingSecurityTestingAndThreatModelValidationTest.java`
- `src/test/java/com/hyrrapp/modules/billing/catalog/Module27FeatureCatalogAndEntitlementTest.java`
- `src/test/java/com/hyrrapp/modules/billing/catalog/SubscriptionFeatureCatalogTest.java`
- `src/test/java/com/hyrrapp/modules/billing/CheckoutOrchestrationEngineTest.java`
- `src/test/java/com/hyrrapp/modules/billing/CompanySeatAndSubscriptionAllocationSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/CouponAndPromotionEngineTest.java`
- `src/test/java/com/hyrrapp/modules/billing/CreditLedgerAndReconciliationSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/CryptographicPaymentVerificationSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/CustomerBillingCenterAndInvoiceSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/CustomerPaymentRecoverySecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/CustomerSubscriptionManagementAndLifecycleSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/CustomerUsageDashboardSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/diagnostics/SubscriptionEndToEndCertificationTest.java`
- `src/test/java/com/hyrrapp/modules/billing/diagnostics/SubscriptionUsageAndReconciliationTest.java`
- `src/test/java/com/hyrrapp/modules/billing/DistributedIdempotencyAndOperationCoordinationSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/DurableWebhookIngestionSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/enforcement/Module28EntitlementEnforcementTest.java`
- `src/test/java/com/hyrrapp/modules/billing/enforcement/RecruitmentEntitlementIntegrationSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/EnterpriseContractLifecycleAndSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/EnterpriseContractPricingEngineTest.java`
- `src/test/java/com/hyrrapp/modules/billing/EnterprisePerformanceScalabilityAndResilienceTest.java`
- `src/test/java/com/hyrrapp/modules/billing/EnterpriseProductionReadinessCertificationTest.java`
- `src/test/java/com/hyrrapp/modules/billing/entitlement/EntitlementEnforcementIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/billing/EntitlementServiceTest.java`
- `src/test/java/com/hyrrapp/modules/billing/FeatureFlagsAndPlanCapabilityRegistrySecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/financial/Module10FinancialLedgerAndInvoicingSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/FlexibleBillingIntervalAndScheduleTest.java`
- `src/test/java/com/hyrrapp/modules/billing/frontend/Module12UnifiedPricingCheckoutAndBillingFrontendTest.java`
- `src/test/java/com/hyrrapp/modules/billing/gateway/Module11BillingApiContractsAndGatewayIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/billing/governance/PlanConfigurationGovernanceTest.java`
- `src/test/java/com/hyrrapp/modules/billing/IdempotentPaymentProcessingSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/InvoiceDocumentDeliverySecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/InvoiceManagementTest.java`
- `src/test/java/com/hyrrapp/modules/billing/InvoiceSnapshotSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/migration/CanonicalBillingDatabaseMigrationTest.java`
- `src/test/java/com/hyrrapp/modules/billing/Module28SubscriptionIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/billing/Module29PaymentAndReconciliationIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/billing/module56/SubscriptionCommercialRulesAndPricingTestSuiteTest.java`
- `src/test/java/com/hyrrapp/modules/billing/module56/SubscriptionDomainStateMachineTestSuiteTest.java`
- `src/test/java/com/hyrrapp/modules/billing/module56/SubscriptionEnterpriseSecurityAndIntegrityTestSuiteTest.java`
- `src/test/java/com/hyrrapp/modules/billing/module56/SubscriptionLifecycleOperationsTestSuiteTest.java`
- `src/test/java/com/hyrrapp/modules/billing/module56/SubscriptionTestFixtures.java`
- `src/test/java/com/hyrrapp/modules/billing/module57/PaymentToSubscriptionEndToEndTestSuiteTest.java`
- `src/test/java/com/hyrrapp/modules/billing/module57/PaymentWebhookTestFixtures.java`
- `src/test/java/com/hyrrapp/modules/billing/module57/RazorpayAdapterContractTestSuiteTest.java`
- `src/test/java/com/hyrrapp/modules/billing/module57/WebhookProcessingAndRecoveryTestSuiteTest.java`
- `src/test/java/com/hyrrapp/modules/billing/module57/WebhookSignatureAndIngestionTestSuiteTest.java`
- `src/test/java/com/hyrrapp/modules/billing/module58/CoreCustomerJourneysTestSuiteTest.java`
- `src/test/java/com/hyrrapp/modules/billing/module58/FinancialInvariantsAndOperationsTestSuiteTest.java`
- `src/test/java/com/hyrrapp/modules/billing/module58/LifecycleAndRecoveryJourneysTestSuiteTest.java`
- `src/test/java/com/hyrrapp/modules/billing/module58/Module58TestFixtures.java`
- `src/test/java/com/hyrrapp/modules/billing/module58/SecurityRedisAndFullJourneyTestSuiteTest.java`
- `src/test/java/com/hyrrapp/modules/billing/module59/BillingAlertsAndRecoveryTestSuiteTest.java`
- `src/test/java/com/hyrrapp/modules/billing/module59/BillingFailureIsolationTestSuiteTest.java`
- `src/test/java/com/hyrrapp/modules/billing/module59/BillingHealthIndicatorTestSuiteTest.java`
- `src/test/java/com/hyrrapp/modules/billing/module59/BillingLoggingAndRedactionTestSuiteTest.java`
- `src/test/java/com/hyrrapp/modules/billing/module59/BillingMetricsTestSuiteTest.java`
- `src/test/java/com/hyrrapp/modules/billing/module59/BillingObservabilityControllerSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/module60/FinancialAndSecurityReleaseInvariantsTest.java`
- `src/test/java/com/hyrrapp/modules/billing/module60/ProductionReadinessAndConfigurationCertificationTest.java`
- `src/test/java/com/hyrrapp/modules/billing/module60/ResilienceAndRecoveryCertificationTest.java`
- `src/test/java/com/hyrrapp/modules/billing/OrganizationBillingAndTenantIsolationSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/outbox/Module13TransactionalOutboxAndEventDeliveryTest.java`
- `src/test/java/com/hyrrapp/modules/billing/payment/RazorpayApiClientTest.java`
- `src/test/java/com/hyrrapp/modules/billing/payment/RazorpayProductionIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/billing/PaymentAndInvoiceAggregateTest.java`
- `src/test/java/com/hyrrapp/modules/billing/PaymentFailureDunningAndRecoverySecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/PaymentFraudSignalsAndRiskEvaluationSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/PaymentMethodsManagementTest.java`
- `src/test/java/com/hyrrapp/modules/billing/PaymentProviderIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/billing/planbuilder/DynamicPlanBuilderTest.java`
- `src/test/java/com/hyrrapp/modules/billing/planbuilder/SuperAdminPlanPermanentDeletionTest.java`
- `src/test/java/com/hyrrapp/modules/billing/PlanVersioningTest.java`
- `src/test/java/com/hyrrapp/modules/billing/policy/Module30SubscriptionPolicyTest.java`
- `src/test/java/com/hyrrapp/modules/billing/PremiumAndProEntitlementFoundationTest.java`
- `src/test/java/com/hyrrapp/modules/billing/PremiumAndProUiIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/billing/PremiumIntegrationTestingAndFinalVerificationTest.java`
- `src/test/java/com/hyrrapp/modules/billing/PremiumSecurityAndAbusePreventionTest.java`
- `src/test/java/com/hyrrapp/modules/billing/PremiumWorkspaceFeaturesAndUsageLimitsTest.java`
- `src/test/java/com/hyrrapp/modules/billing/QuotaEnforcementAndLimitEvaluationSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/reconciliation/Module14FinancialAuditAndReconciliationTest.java`
- `src/test/java/com/hyrrapp/modules/billing/reconciliation/Module29SubscriptionReconciliationTest.java`
- `src/test/java/com/hyrrapp/modules/billing/RedisCacheAndSubscriptionConsistencySecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/RefundManagementTest.java`
- `src/test/java/com/hyrrapp/modules/billing/RefundOrchestrationSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/SecretsManagementAndDataProtectionSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/security/Module15SecretsAndDeploymentSafetyTest.java`
- `src/test/java/com/hyrrapp/modules/billing/security/Module16ZeroTrustTenantIsolationTest.java`
- `src/test/java/com/hyrrapp/modules/billing/security/Module17PaymentFraudAndIdempotencyTest.java`
- `src/test/java/com/hyrrapp/modules/billing/security/Module18BillingDataEncryptionAndPIIProtectionTest.java`
- `src/test/java/com/hyrrapp/modules/billing/security/Module19AbuseDetectionAndRateLimitingTest.java`
- `src/test/java/com/hyrrapp/modules/billing/security/Module20EnterpriseBillingAuditAndReleaseReadinessTest.java`
- `src/test/java/com/hyrrapp/modules/billing/SubscriptionActivationAndEntitlementSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/SubscriptionAggregateTest.java`
- `src/test/java/com/hyrrapp/modules/billing/SubscriptionApiAuthorizationAndOwnershipSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/SubscriptionConcurrencyAndIntegritySecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/SubscriptionEntitlementEngineSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/SubscriptionExceptionLifecycleAndSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/SubscriptionIntegrityAndUsageReconciliationTest.java`
- `src/test/java/com/hyrrapp/modules/billing/SubscriptionLifecycleEngineTest.java`
- `src/test/java/com/hyrrapp/modules/billing/SubscriptionLifecyclePlanChangeIntegrationSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/SubscriptionLifecycleSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/SubscriptionModule01ArchitectureTest.java`
- `src/test/java/com/hyrrapp/modules/billing/SubscriptionOverrideEvaluationEngineTest.java`
- `src/test/java/com/hyrrapp/modules/billing/SubscriptionPlanAggregateTest.java`
- `src/test/java/com/hyrrapp/modules/billing/SubscriptionProrationAndPlanChangeTest.java`
- `src/test/java/com/hyrrapp/modules/billing/SubscriptionReconciliationAndRecoverySecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/SubscriptionRenewalsTest.java`
- `src/test/java/com/hyrrapp/modules/billing/SubscriptionTransitionPolicyTest.java`
- `src/test/java/com/hyrrapp/modules/billing/SubscriptionTrialEligibilityAndConversionTest.java`
- `src/test/java/com/hyrrapp/modules/billing/SuperAdminBillingServiceTest.java`
- `src/test/java/com/hyrrapp/modules/billing/SuperAdminControlledPlanPublishingSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/SuperAdminFinancialReconciliationAndExceptionQueueSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/SuperAdminRetentionAndCohortAnalyticsSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/SuperAdminRevenueAnalyticsSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/SuperAdminSubscriptionOperationsSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/TaxCalculationAndJurisdictionSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/TransactionalOutboxAndDomainEventPublishingSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/TransactionManagementTest.java`
- `src/test/java/com/hyrrapp/modules/billing/UnifiedCheckoutAndPlanSelectionSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/UsageAggregationResetAndOverageSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/billing/UsageLimitEnforcementTest.java`
- `src/test/java/com/hyrrapp/modules/billing/UsageMeteringAndConsumptionRecordingSecurityTest.java`

### Filename-matched frontend test source files

- `frontend/tests/module12-unified-pricing-checkout-billing.test.mjs`
- `frontend/tests/subscription-entitlements-quotas.test.mjs`

## Improved enterprise flow

**Target:** Use signed/idempotent webhook processing; maintain auditable ledger; reconcile refunds/disputes/out-of-order events; enforce quotas atomically; align entitlements through failure and recovery.

````mermaid
flowchart LR
    Actor[Authorized user / trusted event] --> UI[Accessible UI with explicit state]
    UI --> API[Validated Billing and entitlements command/query]
    API --> Auth[Identity, tenant, permission and consent]
    Auth --> Rules[Versioned Billing and entitlements rules and idempotency]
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

- Use signed/idempotent webhook processing; maintain auditable ledger; reconcile refunds/disputes/out-of-order events; enforce quotas atomically; align entitlements through failure and recovery.
- Test this as a complete journey, including valid, invalid, denied, empty, concurrent, retry, provider outage, and persisted-success outcomes where applicable.
- Record the owning team, data classification, tenant scope, retention/deletion, API/event compatibility, alert/runbook, migration/rollback, and accessible UI acceptance.

## Acceptance gate

Close only when source-to-UI behavior matches the contract; role, tenant, duplicate, concurrency, and failure cases have reproducible evidence; data/migration behavior is safe; and the capability is routed in the selected production profile. Use [platform readiness](../platform-readiness.md) for shared controls.
