# featureflag frontend/backend evidence

Mapping declarations:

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
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminEnvironmentController.java:L99 — @PutMapping("/{id}")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminEnvironmentController.java:L112 — @PatchMapping("/{id}/status")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminEnvironmentController.java:L131 — @PostMapping("/{id}/archive")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminEnvironmentController.java:L143 — @GetMapping("/{id}/features")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminEnvironmentController.java:L159 — @GetMapping("/{id}/features/{featureId}")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminEnvironmentController.java:L168 — @PatchMapping("/{id}/features/{featureId}")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureAnalyticsController.java:L18 — @RequestMapping("/api/super-admin/feature-analytics")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureAnalyticsController.java:L25 — @GetMapping("/summary")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureAnalyticsController.java:L36 — @GetMapping("/features/{featureId}")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureAnalyticsController.java:L47 — @GetMapping("/timeseries")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureAnalyticsController.java:L60 — @GetMapping("/environments")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureAnalyticsController.java:L69 — @GetMapping("/rollouts/{rolloutId}")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureAnalyticsController.java:L79 — @GetMapping("/dependencies")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureAnalyticsController.java:L89 — @GetMapping("/errors")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureAnalyticsController.java:L99 — @GetMapping("/events")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureAnalyticsController.java:L111 — @GetMapping("/top-features")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureAnalyticsController.java:L123 — @GetMapping("/health")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureAnalyticsController.java:L129 — @PostMapping("/cleanup")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureAuditController.java:L24 — @RequestMapping("/api/super-admin/feature-audit")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureAuditController.java:L31 — @GetMapping
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureAuditController.java:L60 — @GetMapping("/stats")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureAuditController.java:L66 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureAuditController.java:L72 — @GetMapping("/security-events")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureAuditController.java:L87 — @GetMapping("/feature/{featureKey}")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureAuditController.java:L100 — @PostMapping("/verify-integrity")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureAuditController.java:L119 — @GetMapping("/export")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureDependencyController.java:L25 — @RequestMapping("/api/super-admin/feature-dependencies")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureDependencyController.java:L32 — @GetMapping
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureDependencyController.java:L68 — @PostMapping
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureDependencyController.java:L79 — @GetMapping({"/summary", "/stats"})
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureDependencyController.java:L85 — @GetMapping("/{dependencyId}")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureDependencyController.java:L93 — @PutMapping("/{dependencyId}")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureDependencyController.java:L105 — @PostMapping("/{dependencyId}/deactivate")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureDependencyController.java:L116 — @DeleteMapping("/{dependencyId}")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureDependencyController.java:L132 — @PostMapping("/validate")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureDependencyController.java:L143 — @GetMapping("/features/{featureId}/dependencies")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureDependencyController.java:L151 — @GetMapping("/features/{featureId}/dependents")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureDependencyController.java:L159 — @GetMapping("/features/{featureId}/preview")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureDependencyController.java:L167 — @GetMapping("/{dependencyId}/history")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureEvaluationController.java:L16 — @RequestMapping("/api/super-admin/features/evaluation")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureEvaluationController.java:L23 — @PostMapping("/diagnostics")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureFlagController.java:L22 — @RequestMapping({"/api/super-admin/features", "/api/admin/features", "/api/app/admin/features"})
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureFlagController.java:L29 — @GetMapping
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureFlagController.java:L47 — @GetMapping("/stats")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureFlagController.java:L53 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureFlagController.java:L59 — @GetMapping("/key/{key}")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureFlagController.java:L65 — @PostMapping
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureFlagController.java:L78 — @PutMapping("/{id}")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureFlagController.java:L91 — @PatchMapping("/{id}/status")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureFlagController.java:L104 — @PutMapping("/{id}/toggle")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureFlagController.java:L122 — @PostMapping("/{id}/archive")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureFlagController.java:L136 — @GetMapping("/{id}/history")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureScheduleController.java:L26 — @RequestMapping("/api/super-admin/feature-schedules")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureScheduleController.java:L33 — @GetMapping
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureScheduleController.java:L78 — @PostMapping
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureScheduleController.java:L91 — @GetMapping("/summary")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureScheduleController.java:L97 — @GetMapping("/{scheduleId}")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureScheduleController.java:L103 — @PutMapping("/{scheduleId}")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureScheduleController.java:L116 — @PostMapping("/{scheduleId}/cancel")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureScheduleController.java:L128 — @PostMapping("/{scheduleId}/retry")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminFeatureScheduleController.java:L140 — @GetMapping("/{scheduleId}/history")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminRolloutController.java:L25 — @RequestMapping("/api/super-admin/rollouts")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminRolloutController.java:L32 — @GetMapping
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminRolloutController.java:L86 — @GetMapping("/stats")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminRolloutController.java:L92 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminRolloutController.java:L98 — @PostMapping
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminRolloutController.java:L111 — @PutMapping("/{id}")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminRolloutController.java:L124 — @PostMapping("/{id}/activate")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminRolloutController.java:L136 — @PostMapping("/{id}/pause")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminRolloutController.java:L148 — @PostMapping("/{id}/resume")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminRolloutController.java:L160 — @PostMapping("/{id}/stop")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminRolloutController.java:L172 — @PostMapping("/{id}/archive")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminRolloutController.java:L184 — @PostMapping("/{id}/preview")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminTargetingRuleController.java:L28 — @RequestMapping("/api/super-admin")
- src/main/java/com/hyrrapp/modules/featureflag/controller/SuperAdminTargetingRuleController.java:L35 — @GetMapping("/features/{featureId}/environments/{environmentId}/targeting-rules")

Frontend candidates:

- frontend\tests\module48-feature-flags-rollout.test.mjs

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as featureflag controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
