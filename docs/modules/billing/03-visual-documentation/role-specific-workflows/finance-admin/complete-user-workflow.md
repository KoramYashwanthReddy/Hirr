# FINANCE_ADMIN workflow in billing

Mapping candidates:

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

Full workflow and failure/recovery paths are unverified.

```mermaid
flowchart TD
 A[Role caller] --> B[Security checks]
 B --> C[Controller mapping]
 C --> D[Operation detail requires method audit]
```
