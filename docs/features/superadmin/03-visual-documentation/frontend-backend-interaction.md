# superadmin frontend/backend evidence

Mapping declarations:

- src/main/java/com/hyrrapp/modules/superadmin/controller/ApiDocsController.java:L18 — @RequestMapping({"/api/super-admin/docs", "/api/super-admin/api-docs"})
- src/main/java/com/hyrrapp/modules/superadmin/controller/ApiDocsController.java:L24 — @GetMapping
- src/main/java/com/hyrrapp/modules/superadmin/controller/ApiDocsController.java:L36 — @GetMapping("/stats")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ApiDocsController.java:L42 — @GetMapping("/activity")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ApiDocsController.java:L48 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ApiDocsController.java:L54 — @GetMapping("/openapi")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ApiIntegrationsController.java:L17 — @RequestMapping({"/api/super-admin/integrations", "/api/admin/integrations", "/api/app/admin/integrations"})
- src/main/java/com/hyrrapp/modules/superadmin/controller/ApiIntegrationsController.java:L24 — @GetMapping
- src/main/java/com/hyrrapp/modules/superadmin/controller/ApiIntegrationsController.java:L30 — @PutMapping("/google-oauth")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ApiIntegrationsController.java:L38 — @PostMapping("/google-oauth/toggle")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ApiIntegrationsController.java:L46 — @PutMapping("/database")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ApiIntegrationsController.java:L54 — @PostMapping("/database/test")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ApiIntegrationsController.java:L61 — @PutMapping("/smtp")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ApiIntegrationsController.java:L69 — @PostMapping("/smtp/test")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ApiIntegrationsController.java:L77 — @PutMapping("/rest-api")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ApiIntegrationsController.java:L85 — @PostMapping("/rest-api/regenerate-key")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ApiIntegrationsController.java:L92 — @PostMapping("/test-all")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ApiIntegrationsController.java:L99 — @GetMapping("/logs")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ApiIntegrationsController.java:L105 — @GetMapping("/webhooks")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ApiIntegrationsController.java:L111 — @PostMapping("/webhooks")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ApiIntegrationsController.java:L119 — @DeleteMapping("/webhooks/{id}")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ApiIntegrationsController.java:L127 — @GetMapping("/system-health")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ApiIntegrationsController.java:L133 — @GetMapping("/docs")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ApiIntegrationsController.java:L139 — @GetMapping("/docs/{topicKey}")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalAuditController.java:L38 — @RequestMapping({"/api/v1/audit/canonical-events", "/api/super-admin/audit-events"})
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalAuditController.java:L46 — @GetMapping
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalAuditController.java:L70 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalAuditController.java:L84 — @GetMapping("/ref/{eventRef}")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalAuditController.java:L98 — @GetMapping("/stats")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalAuditController.java:L105 — @GetMapping("/integrity/verify")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalAuditController.java:L119 — @PostMapping("/export")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalAuditController.java:L146 — @GetMapping("/correlations/{correlationId}")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalPlatformGovernanceController.java:L31 — @RequestMapping({"/api/v1/admin/platform", "/api/super-admin/governance"})
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalPlatformGovernanceController.java:L38 — @GetMapping("/settings")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalPlatformGovernanceController.java:L44 — @PutMapping("/settings")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalPlatformGovernanceController.java:L53 — @PostMapping("/settings")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalPlatformGovernanceController.java:L62 — @GetMapping("/maintenance")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalPlatformGovernanceController.java:L68 — @PostMapping("/maintenance/toggle")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalPlatformGovernanceController.java:L77 — @PostMapping("/operations/run")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalPlatformGovernanceController.java:L87 — @GetMapping("/operations")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalPlatformGovernanceController.java:L96 — @GetMapping("/operations/{operationRef}")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalPlatformGovernanceController.java:L103 — @PostMapping("/operations/{operationRef}/cancel")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalPlatformGovernanceController.java:L112 — @GetMapping("/assets")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalPlatformGovernanceController.java:L118 — @PostMapping("/assets")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalPlatformGovernanceController.java:L128 — @PostMapping("/reset/request")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalPlatformGovernanceController.java:L138 — @GetMapping("/reset/requests")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ControlledPlanPublishingController.java:L17 — @RequestMapping("/api/super-admin/billing/publishing")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ControlledPlanPublishingController.java:L24 — @GetMapping("/overview")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ControlledPlanPublishingController.java:L30 — @PostMapping("/plans/{versionId}/validate")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ControlledPlanPublishingController.java:L36 — @GetMapping("/plans/{draftVersionId}/diff")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ControlledPlanPublishingController.java:L42 — @PostMapping("/plans/{versionId}/submit-approval")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ControlledPlanPublishingController.java:L53 — @PostMapping("/plans/{versionId}/approve")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ControlledPlanPublishingController.java:L63 — @PostMapping("/plans/{versionId}/reject")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ControlledPlanPublishingController.java:L74 — @PostMapping("/plans/{versionId}/schedule")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ControlledPlanPublishingController.java:L84 — @PostMapping("/plans/{versionId}/cancel-schedule")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ControlledPlanPublishingController.java:L95 — @PostMapping("/plans/{versionId}/publish-now")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ControlledPlanPublishingController.java:L104 — @PostMapping("/plans/{versionId}/deprecate")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ControlledPlanPublishingController.java:L115 — @PostMapping("/plans/{versionId}/retire")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ControlledPlanPublishingController.java:L126 — @GetMapping("/plans/retirement-impact/{planId}")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ControlledPlanPublishingController.java:L132 — @GetMapping("/configuration")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ControlledPlanPublishingController.java:L138 — @PutMapping("/configuration")
- src/main/java/com/hyrrapp/modules/superadmin/controller/ControlledPlanPublishingController.java:L147 — @PostMapping("/scheduled-jobs/execute-due")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L24 — @RequestMapping({"/api/super-admin/billing", "/api/admin/billing", "/api/app/admin/billing"})
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L56 — @GetMapping("/monitoring/metrics")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L65 — @GetMapping("/architecture-status")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L71 — @GetMapping({"/overview", "/stats"})
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L76 — @GetMapping("/active-subscription")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L82 — @GetMapping("/plans")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L87 — @PostMapping("/plans")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L95 — @DeleteMapping("/plans/{id}")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L104 — @PatchMapping("/plans/{id}/status")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L115 — @GetMapping("/plans/catalog")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L120 — @GetMapping("/plans/{id}/definition")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L125 — @GetMapping("/plans/{id}/versions")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L130 — @GetMapping("/plans/versions/{versionId}")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L135 — @PostMapping("/plans/{id}/versions")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L144 — @PostMapping("/plans/versions/{versionId}/clone")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L154 — @PutMapping("/plans/versions/{versionId}")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L163 — @PostMapping("/plans/versions/{versionId}/publish")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L171 — @PostMapping("/plans/versions/{versionId}/retire")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L179 — @PostMapping("/plans/versions/{versionId}/archive")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L188 — @GetMapping("/plans/{id}/prices/history")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L193 — @GetMapping("/plans/{id}/prices/resolve")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L209 — @PostMapping("/plans/{id}/prices/change")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L219 — @PostMapping("/plans/prices/{priceId}/cancel")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L231 — @GetMapping("/accounts")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L246 — @GetMapping("/accounts/{id}")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L252 — @PostMapping("/accounts/reconcile")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L260 — @GetMapping("/schedules/due")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L271 — @GetMapping("/subscriptions/{id}/schedule")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L278 — @PostMapping("/trials/process-expirations")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L290 — @GetMapping("/addons")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L295 — @PostMapping("/addons")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L304 — @GetMapping({"/subscriptions", "/subscriptions/all"})
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L312 — @GetMapping("/subscriptions/company")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L317 — @GetMapping("/subscriptions/individual")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L322 — @GetMapping("/subscriptions/{id}/lifecycle-status")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L327 — @PostMapping("/subscriptions/{id}/cancel")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L338 — @PostMapping("/subscriptions/{id}/revoke-cancellation")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java:L346 — @PostMapping("/subscriptions/{id}/suspend")

Frontend candidates:

- frontend\app\superadmin\administrators\api.js
- frontend\app\superadmin\administrators\index.html
- frontend\app\superadmin\administrators\script.js
- frontend\app\superadmin\administrators\style.css
- frontend\app\superadmin\analytics\api.js
- frontend\app\superadmin\analytics\index.html
- frontend\app\superadmin\analytics\script.js
- frontend\app\superadmin\analytics\style.css
- frontend\app\superadmin\api.js
- frontend\app\superadmin\api-docs\api.js
- frontend\app\superadmin\api-docs\index.html
- frontend\app\superadmin\api-docs\script.js
- frontend\app\superadmin\api-docs\style.css
- frontend\app\superadmin\applications\api.js
- frontend\app\superadmin\applications\index.html
- frontend\app\superadmin\applications\script.js
- frontend\app\superadmin\applications\style.css
- frontend\app\superadmin\audit-logs\api.js
- frontend\app\superadmin\audit-logs\index.html
- frontend\app\superadmin\audit-logs\script.js

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as superadmin controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
