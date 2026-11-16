# FINANCE_ADMIN permission evidence in billing

- src/main/java/com/hyrrapp/modules/billing/controller/FinancialLedgerAdminController.java:L32 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'FINANCE_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/InvoiceAdminController.java:L131 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'FINANCE_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/ReconciliationAdminController.java:L19 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'FINANCE_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/RefundAdminController.java:L26 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'FINANCE_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/controller/SubscriptionLifecycleAdminController.java:L22 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'FINANCE_ADMIN')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
