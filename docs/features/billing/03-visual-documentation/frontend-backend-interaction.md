# billing frontend/backend evidence

Mapping declarations:

- src/main/java/com/hyrrapp/modules/billing/audit/SuperAdminBillingAuditController.java:L21 — @RequestMapping({"/api/v1/admin/billing/audit", "/api/super-admin/billing/audit-trail"})
- src/main/java/com/hyrrapp/modules/billing/audit/SuperAdminBillingAuditController.java:L29 — @GetMapping("/metrics")
- src/main/java/com/hyrrapp/modules/billing/audit/SuperAdminBillingAuditController.java:L34 — @GetMapping
- src/main/java/com/hyrrapp/modules/billing/audit/SuperAdminBillingAuditController.java:L54 — @GetMapping("/{eventId}")
- src/main/java/com/hyrrapp/modules/billing/audit/SuperAdminBillingAuditController.java:L61 — @GetMapping("/resources/{resourceType}/{resourceId}")
- src/main/java/com/hyrrapp/modules/billing/audit/SuperAdminBillingAuditController.java:L70 — @PostMapping("/integrity/verify")
- src/main/java/com/hyrrapp/modules/billing/audit/SuperAdminBillingAuditController.java:L79 — @GetMapping("/integrity/verification-runs")
- src/main/java/com/hyrrapp/modules/billing/audit/SuperAdminBillingAuditController.java:L85 — @GetMapping("/integrity/verification-runs/{runId}")
- src/main/java/com/hyrrapp/modules/billing/audit/SuperAdminBillingAuditController.java:L92 — @GetMapping("/integrity/records/{eventId}")
- src/main/java/com/hyrrapp/modules/billing/audit/SuperAdminBillingAuditController.java:L98 — @GetMapping("/export")
- src/main/java/com/hyrrapp/modules/billing/cache/SuperAdminCacheController.java:L15 — @RequestMapping("/api/v1/admin/cache")
- src/main/java/com/hyrrapp/modules/billing/cache/SuperAdminCacheController.java:L23 — @GetMapping("/metrics")
- src/main/java/com/hyrrapp/modules/billing/cache/SuperAdminCacheController.java:L28 — @GetMapping("/policies")
- src/main/java/com/hyrrapp/modules/billing/cache/SuperAdminCacheController.java:L33 — @PostMapping("/refresh/plans")
- src/main/java/com/hyrrapp/modules/billing/cache/SuperAdminCacheController.java:L46 — @PostMapping("/invalidate/{category}")
- src/main/java/com/hyrrapp/modules/billing/cache/SuperAdminCacheController.java:L72 — @GetMapping("/diagnostics")
- src/main/java/com/hyrrapp/modules/billing/cache/SuperAdminCacheController.java:L91 — @PostMapping("/metrics/reset")
- src/main/java/com/hyrrapp/modules/billing/catalog/SubscriptionFeatureCatalogController.java:L17 — @RequestMapping({"/api/v1/superadmin/subscription/catalog", "/api/super-admin/subscription/catalog"})
- src/main/java/com/hyrrapp/modules/billing/catalog/SubscriptionFeatureCatalogController.java:L24 — @GetMapping("/features")
- src/main/java/com/hyrrapp/modules/billing/catalog/SubscriptionFeatureCatalogController.java:L42 — @GetMapping("/features/{featureKey}")
- src/main/java/com/hyrrapp/modules/billing/catalog/SubscriptionFeatureCatalogController.java:L48 — @PostMapping("/features")
- src/main/java/com/hyrrapp/modules/billing/catalog/SubscriptionFeatureCatalogController.java:L57 — @PatchMapping("/features/{featureKey}/status")
- src/main/java/com/hyrrapp/modules/billing/catalog/SubscriptionFeatureCatalogController.java:L66 — @DeleteMapping("/features/{featureKey}")
- src/main/java/com/hyrrapp/modules/billing/catalog/SubscriptionFeatureCatalogController.java:L72 — @PostMapping("/validate-config")
- src/main/java/com/hyrrapp/modules/billing/catalog/SubscriptionFeatureCatalogController.java:L83 — @GetMapping("/metrics")
- src/main/java/com/hyrrapp/modules/billing/catalog/SubscriptionFeatureCatalogController.java:L89 — @GetMapping("/metrics/{metricKey}")
- src/main/java/com/hyrrapp/modules/billing/catalog/SubscriptionFeatureCatalogController.java:L95 — @GetMapping("/diagnostics")
- src/main/java/com/hyrrapp/modules/billing/catalog/SubscriptionPublicCatalogController.java:L12 — @RequestMapping("/api/v1/subscription/catalog")
- src/main/java/com/hyrrapp/modules/billing/catalog/SubscriptionPublicCatalogController.java:L18 — @GetMapping("/features")
- src/main/java/com/hyrrapp/modules/billing/catalog/SubscriptionPublicCatalogController.java:L33 — @GetMapping("/features/{featureKey}")
- src/main/java/com/hyrrapp/modules/billing/checkout/CheckoutAdminController.java:L16 — @RequestMapping({"/api/v1/admin/billing/checkouts", "/api/super-admin/billing/checkouts"})
- src/main/java/com/hyrrapp/modules/billing/checkout/CheckoutAdminController.java:L24 — @GetMapping
- src/main/java/com/hyrrapp/modules/billing/checkout/CheckoutAdminController.java:L32 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/billing/checkout/CheckoutAdminController.java:L38 — @PostMapping("/expire-sweeper")
- src/main/java/com/hyrrapp/modules/billing/checkout/CheckoutAdminController.java:L47 — @PostMapping("/{id}/expire")
- src/main/java/com/hyrrapp/modules/billing/checkout/CheckoutCustomerController.java:L15 — @RequestMapping("/api/v1/billing/checkouts")
- src/main/java/com/hyrrapp/modules/billing/checkout/CheckoutCustomerController.java:L22 — @PostMapping("/preview")
- src/main/java/com/hyrrapp/modules/billing/checkout/CheckoutCustomerController.java:L32 — @PostMapping
- src/main/java/com/hyrrapp/modules/billing/checkout/CheckoutCustomerController.java:L42 — @GetMapping("/{checkoutReference}/confirmation")
- src/main/java/com/hyrrapp/modules/billing/checkout/CheckoutCustomerController.java:L52 — @GetMapping("/{checkoutReference}")
- src/main/java/com/hyrrapp/modules/billing/checkout/CheckoutCustomerController.java:L61 — @PostMapping("/{checkoutReference}/payment")
- src/main/java/com/hyrrapp/modules/billing/checkout/CheckoutCustomerController.java:L72 — @PostMapping("/{checkoutReference}/complete")
- src/main/java/com/hyrrapp/modules/billing/checkout/CheckoutCustomerController.java:L83 — @PostMapping("/{checkoutReference}/cancel")
- src/main/java/com/hyrrapp/modules/billing/checkout/CheckoutCustomerController.java:L94 — @PostMapping("/{checkoutReference}/retry")
- src/main/java/com/hyrrapp/modules/billing/checkout/CheckoutCustomerController.java:L104 — @GetMapping
- src/main/java/com/hyrrapp/modules/billing/concurrency/SuperAdminConcurrencyDiagnosticsController.java:L19 — @RequestMapping("/api/v1/admin/concurrency-diagnostics")
- src/main/java/com/hyrrapp/modules/billing/concurrency/SuperAdminConcurrencyDiagnosticsController.java:L27 — @GetMapping("/metrics")
- src/main/java/com/hyrrapp/modules/billing/concurrency/SuperAdminConcurrencyDiagnosticsController.java:L35 — @GetMapping("/recent-conflicts")
- src/main/java/com/hyrrapp/modules/billing/concurrency/SuperAdminConcurrencyDiagnosticsController.java:L43 — @PostMapping("/reset")
- src/main/java/com/hyrrapp/modules/billing/contract/controller/EnterpriseContractCustomerController.java:L34 — @GetMapping("/api/v1/organizations/{organizationId}/subscription-pricing")
- src/main/java/com/hyrrapp/modules/billing/contract/controller/EnterpriseContractCustomerController.java:L59 — @GetMapping("/api/v1/organizations/{organizationId}/enterprise-contract")
- src/main/java/com/hyrrapp/modules/billing/contract/controller/EnterpriseContractCustomerController.java:L82 — @GetMapping("/api/v1/enterprise-contracts/{contractId}")
- src/main/java/com/hyrrapp/modules/billing/contract/controller/EnterpriseContractCustomerController.java:L101 — @GetMapping("/api/v1/enterprise-contracts/{contractId}/versions")
- src/main/java/com/hyrrapp/modules/billing/contract/controller/EnterpriseContractCustomerController.java:L120 — @GetMapping("/api/v1/enterprise-contracts/{contractId}/pricing-terms")
- src/main/java/com/hyrrapp/modules/billing/contract/controller/EnterpriseContractCustomerController.java:L143 — @PostMapping("/api/v1/enterprise-contracts/{contractId}/pricing-preview")
- src/main/java/com/hyrrapp/modules/billing/contract/controller/EnterpriseContractCustomerController.java:L167 — @GetMapping("/api/v1/enterprise-contracts/{contractId}/documents")
- src/main/java/com/hyrrapp/modules/billing/contract/controller/SuperAdminEnterpriseContractController.java:L24 — @RequestMapping("/api/v1/admin/enterprise-contracts")
- src/main/java/com/hyrrapp/modules/billing/contract/controller/SuperAdminEnterpriseContractController.java:L36 — @GetMapping("/summary")
- src/main/java/com/hyrrapp/modules/billing/contract/controller/SuperAdminEnterpriseContractController.java:L45 — @GetMapping
- src/main/java/com/hyrrapp/modules/billing/contract/controller/SuperAdminEnterpriseContractController.java:L62 — @GetMapping("/pending-approval")
- src/main/java/com/hyrrapp/modules/billing/contract/controller/SuperAdminEnterpriseContractController.java:L75 — @GetMapping("/expiring")
- src/main/java/com/hyrrapp/modules/billing/contract/controller/SuperAdminEnterpriseContractController.java:L87 — @GetMapping("/{contractId}")
- src/main/java/com/hyrrapp/modules/billing/contract/controller/SuperAdminEnterpriseContractController.java:L99 — @PostMapping
- src/main/java/com/hyrrapp/modules/billing/contract/controller/SuperAdminEnterpriseContractController.java:L113 — @PutMapping("/{contractId}")
- src/main/java/com/hyrrapp/modules/billing/contract/controller/SuperAdminEnterpriseContractController.java:L127 — @PostMapping("/{contractId}/submit")
- src/main/java/com/hyrrapp/modules/billing/contract/controller/SuperAdminEnterpriseContractController.java:L141 — @PostMapping("/{contractId}/review")
- src/main/java/com/hyrrapp/modules/billing/contract/controller/SuperAdminEnterpriseContractController.java:L155 — @PostMapping("/{contractId}/approve")
- src/main/java/com/hyrrapp/modules/billing/contract/controller/SuperAdminEnterpriseContractController.java:L169 — @PostMapping("/{contractId}/reject")
- src/main/java/com/hyrrapp/modules/billing/contract/controller/SuperAdminEnterpriseContractController.java:L183 — @PostMapping("/{contractId}/publish")
- src/main/java/com/hyrrapp/modules/billing/contract/controller/SuperAdminEnterpriseContractController.java:L197 — @PostMapping("/{contractId}/suspend")
- src/main/java/com/hyrrapp/modules/billing/contract/controller/SuperAdminEnterpriseContractController.java:L211 — @PostMapping("/{contractId}/resume")
- src/main/java/com/hyrrapp/modules/billing/contract/controller/SuperAdminEnterpriseContractController.java:L224 — @PostMapping("/{contractId}/terminate")
- src/main/java/com/hyrrapp/modules/billing/contract/controller/SuperAdminEnterpriseContractController.java:L238 — @PostMapping("/{contractId}/cancel")
- src/main/java/com/hyrrapp/modules/billing/contract/controller/SuperAdminEnterpriseContractController.java:L252 — @GetMapping("/{contractId}/versions")
- src/main/java/com/hyrrapp/modules/billing/contract/controller/SuperAdminEnterpriseContractController.java:L264 — @GetMapping("/{contractId}/versions/{versionId}")
- src/main/java/com/hyrrapp/modules/billing/contract/controller/SuperAdminEnterpriseContractController.java:L277 — @PostMapping("/{contractId}/versions")
- src/main/java/com/hyrrapp/modules/billing/contract/controller/SuperAdminEnterpriseContractController.java:L292 — @GetMapping("/{contractId}/history")
- src/main/java/com/hyrrapp/modules/billing/contract/controller/SuperAdminEnterpriseContractController.java:L304 — @GetMapping("/{contractId}/documents")
- src/main/java/com/hyrrapp/modules/billing/contract/controller/SuperAdminEnterpriseContractController.java:L316 — @PostMapping("/{contractId}/documents")
- src/main/java/com/hyrrapp/modules/billing/contract/controller/SuperAdminEnterpriseContractController.java:L334 — @GetMapping("/{contractId}/renewal-preview")
- src/main/java/com/hyrrapp/modules/billing/contract/controller/SuperAdminEnterpriseContractController.java:L346 — @PostMapping("/{contractId}/pricing-preview")
- src/main/java/com/hyrrapp/modules/billing/controller/BillingAccountController.java:L30 — @RequestMapping({"/api/v1/billing/account", "/api/v1/billing/accounts"})
- src/main/java/com/hyrrapp/modules/billing/controller/BillingAccountController.java:L47 — @GetMapping("/options")
- src/main/java/com/hyrrapp/modules/billing/controller/BillingAccountController.java:L95 — @GetMapping("/me")
- src/main/java/com/hyrrapp/modules/billing/controller/BillingAccountController.java:L102 — @GetMapping("/company/{companyId}")
- src/main/java/com/hyrrapp/modules/billing/controller/BillingAccountController.java:L112 — @GetMapping("/{accountId}")
- src/main/java/com/hyrrapp/modules/billing/controller/BillingAccountController.java:L121 — @GetMapping("/{accountId}/audit-trail")
- src/main/java/com/hyrrapp/modules/billing/controller/BillingAccountController.java:L133 — @PutMapping("/{accountId}")
- src/main/java/com/hyrrapp/modules/billing/controller/BillingAccountController.java:L144 — @GetMapping("/{accountId}/subscriptions")
- src/main/java/com/hyrrapp/modules/billing/controller/BillingAccountController.java:L153 — @GetMapping("/{accountId}/invoices")
- src/main/java/com/hyrrapp/modules/billing/controller/BillingAccountController.java:L162 — @GetMapping("/{accountId}/invoices/{invoiceId}")
- src/main/java/com/hyrrapp/modules/billing/controller/BillingAccountController.java:L183 — @GetMapping("/{accountId}/members")
- src/main/java/com/hyrrapp/modules/billing/controller/BillingPermissionCustomerController.java:L19 — @RequestMapping("/api/v1/billing/company/{companyId}/permissions")
- src/main/java/com/hyrrapp/modules/billing/controller/BillingPermissionCustomerController.java:L26 — @GetMapping("/catalog")
- src/main/java/com/hyrrapp/modules/billing/controller/BillingPermissionCustomerController.java:L35 — @GetMapping("/effective")
- src/main/java/com/hyrrapp/modules/billing/controller/BillingPermissionCustomerController.java:L46 — @GetMapping("/assignments")
- src/main/java/com/hyrrapp/modules/billing/controller/BillingPermissionCustomerController.java:L58 — @PostMapping("/assignments")
- src/main/java/com/hyrrapp/modules/billing/controller/BillingPermissionCustomerController.java:L70 — @PostMapping("/assignments/{assignmentId}/revoke")
- src/main/java/com/hyrrapp/modules/billing/controller/BillingPermissionCustomerController.java:L82 — @GetMapping("/audit-logs")
- src/main/java/com/hyrrapp/modules/billing/controller/CanonicalAdminPlanController.java:L34 — @RequestMapping("/api/v1/admin/plans")

Frontend candidates:

- frontend\app\admin\billing\api.js
- frontend\app\admin\billing\index.html
- frontend\app\admin\billing\script.js
- frontend\app\admin\billing\style.css
- frontend\app\billing-support-specialist\api.js
- frontend\app\billing-support-specialist\dashboard.api.js
- frontend\app\billing-support-specialist\dashboard.css
- frontend\app\billing-support-specialist\dashboard.html
- frontend\app\billing-support-specialist\dashboard.js
- frontend\app\billing-support-specialist\index.html
- frontend\app\billing-support-specialist\script.js
- frontend\app\company-owner\business\subscription-billing\modules\recruitment-quotas.js
- frontend\app\company-owner\business\subscription-billing\modules\subscription-policies.js
- frontend\app\company-owner\business\subscription-billing\modules\subscription-reconciliation.js
- frontend\app\company-owner\business\subscription-billing\subscription-billing.api.js
- frontend\app\company-owner\business\subscription-billing\subscription-billing.css
- frontend\app\company-owner\business\subscription-billing\subscription-billing.html
- frontend\app\company-owner\business\subscription-billing\subscription-billing.js
- frontend\app\superadmin\billing\analytics\analytics.api.js
- frontend\app\superadmin\billing\analytics\analytics.css

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as billing controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
