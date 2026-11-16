# billing business rule evidence

Role source lines:

- src/main/java/com/hyrrapp/modules/billing/audit/SuperAdminBillingAuditController.java:L22 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/audit/SuperAdminBillingAuditController.java:L22 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/cache/SuperAdminCacheController.java:L17 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/cache/SuperAdminCacheController.java:L17 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/catalog/SubscriptionFeatureCatalogController.java:L19 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/catalog/SubscriptionFeatureCatalogController.java:L19 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/checkout/CheckoutAdminController.java:L19 @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/CanonicalAdminPlanController.java:L35 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/CanonicalAdminPlanController.java:L35 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/DunningAdminController.java:L20 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/DunningAdminController.java:L20 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/EntitlementAdminController.java:L20 @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/FinancialLedgerAdminController.java:L32 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'FINANCE_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/FinancialLedgerAdminController.java:L32 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'FINANCE_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/FinancialLedgerAdminController.java:L32 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'FINANCE_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/InvoiceAdminController.java:L39 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/InvoiceAdminController.java:L39 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/InvoiceAdminController.java:L50 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/InvoiceAdminController.java:L50 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/InvoiceAdminController.java:L61 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/InvoiceAdminController.java:L61 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/InvoiceAdminController.java:L76 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/InvoiceAdminController.java:L76 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/InvoiceAdminController.java:L89 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/InvoiceAdminController.java:L89 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/InvoiceAdminController.java:L103 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/InvoiceAdminController.java:L103 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/InvoiceAdminController.java:L116 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/InvoiceAdminController.java:L116 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/InvoiceAdminController.java:L131 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'FINANCE_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/InvoiceAdminController.java:L131 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'FINANCE_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/InvoiceAdminController.java:L131 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'FINANCE_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/InvoiceAdminController.java:L146 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/InvoiceAdminController.java:L146 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/InvoiceAdminController.java:L162 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")

Enum/status types:

- src/main/java/com/hyrrapp/modules/billing/audit/AuditActorType.java
- src/main/java/com/hyrrapp/modules/billing/audit/AuditIntegrityStatus.java
- src/main/java/com/hyrrapp/modules/billing/capability/FeatureDependencyType.java
- src/main/java/com/hyrrapp/modules/billing/capability/PlanCapabilityStatus.java
- src/main/java/com/hyrrapp/modules/billing/catalog/EntitlementType.java
- src/main/java/com/hyrrapp/modules/billing/catalog/FeatureStatus.java
- src/main/java/com/hyrrapp/modules/billing/checkout/CheckoutOperationType.java
- src/main/java/com/hyrrapp/modules/billing/checkout/CheckoutStatus.java
- src/main/java/com/hyrrapp/modules/billing/contract/domain/ContractDiscountType.java
- src/main/java/com/hyrrapp/modules/billing/contract/domain/ContractStatus.java
- src/main/java/com/hyrrapp/modules/billing/contract/domain/ContractType.java
- src/main/java/com/hyrrapp/modules/billing/contract/domain/ContractVersionStatus.java
- src/main/java/com/hyrrapp/modules/billing/dunning/RecoveryAttemptType.java
- src/main/java/com/hyrrapp/modules/billing/dunning/RecoveryStatus.java
- src/main/java/com/hyrrapp/modules/billing/enforcement/entity/RecruitmentReservationStatus.java
- src/main/java/com/hyrrapp/modules/billing/entitlement/EntitlementStatus.java
- src/main/java/com/hyrrapp/modules/billing/entitlement/EntitlementValueType.java
- src/main/java/com/hyrrapp/modules/billing/entity/BillingAccountStatus.java
- src/main/java/com/hyrrapp/modules/billing/entity/BillingAccountType.java
- src/main/java/com/hyrrapp/modules/billing/entity/CouponStatus.java
- src/main/java/com/hyrrapp/modules/billing/entity/DiscountType.java
- src/main/java/com/hyrrapp/modules/billing/entity/FinancialAdjustmentStatus.java
- src/main/java/com/hyrrapp/modules/billing/entity/FinancialAdjustmentType.java
- src/main/java/com/hyrrapp/modules/billing/entity/FinancialLedgerEntryType.java
- src/main/java/com/hyrrapp/modules/billing/entity/InvoiceCorrectionType.java

Transitions require method-level verification.
