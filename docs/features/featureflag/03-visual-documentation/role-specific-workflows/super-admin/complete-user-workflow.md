# SUPER_ADMIN workflow in featureflag

Mapping candidates:

- src/main/java/com/hyrrapp/modules/featureflag/controller/CompanyFeatureAnalyticsController.java:L23 — @RequestMapping("/api/company/feature-analytics")
- src/main/java/com/hyrrapp/modules/featureflag/controller/CompanyFeatureAnalyticsController.java:L31 — @GetMapping("/summary")
- src/main/java/com/hyrrapp/modules/featureflag/controller/CompanyFeatureAnalyticsController.java:L43 — @GetMapping("/timeseries")
- src/main/java/com/hyrrapp/modules/featureflag/controller/CompanyFeatureAnalyticsController.java:L57 — @GetMapping("/top-features")
- src/main/java/com/hyrrapp/modules/featureflag/controller/CompanyFeatureAuditController.java:L24 — @RequestMapping("/api/company/feature-audit")
- src/main/java/com/hyrrapp/modules/featureflag/controller/CompanyFeatureAuditController.java:L32 — @GetMapping
- src/main/java/com/hyrrapp/modules/featureflag/controller/FeatureEvaluationController.java:L14 — @RequestMapping("/api/features")
- src/main/java/com/hyrrapp/modules/featureflag/controller/FeatureEvaluationController.java:L21 — @GetMapping("/evaluate/{featureKey}")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminCompanyOverrideController.java:L26 — @RequestMapping("/api/super-admin/company-overrides")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminCompanyOverrideController.java:L33 — @GetMapping
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminCompanyOverrideController.java:L80 — @PostMapping
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminCompanyOverrideController.java:L91 — @GetMapping("/summary")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminCompanyOverrideController.java:L97 — @GetMapping("/{overrideId}")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminCompanyOverrideController.java:L105 — @PutMapping("/{overrideId}")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminCompanyOverrideController.java:L117 — @PostMapping("/{overrideId}/revoke")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminCompanyOverrideController.java:L128 — @GetMapping("/{overrideId}/history")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminCompanyOverrideController.java:L136 — @GetMapping("/companies/{companyId}")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminCompanyOverrideController.java:L144 — @GetMapping("/companies/{companyId}/features/{featureKey}/effective")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminEnvironmentController.java:L27 — @RequestMapping("/api/super-admin/environments")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminEnvironmentController.java:L34 — @GetMapping
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminEnvironmentController.java:L62 — @GetMapping("/active")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminEnvironmentController.java:L68 — @GetMapping("/stats")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminEnvironmentController.java:L74 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminEnvironmentController.java:L80 — @GetMapping("/key/{key}")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminEnvironmentController.java:L86 — @PostMapping

Full workflow and failure/recovery paths are unverified.

```mermaid
flowchart TD
 A[Role caller] --> B[Security checks]
 B --> C[Controller mapping]
 C --> D[Operation detail requires method audit]
```
