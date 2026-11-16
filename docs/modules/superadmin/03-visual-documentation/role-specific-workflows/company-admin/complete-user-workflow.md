# COMPANY_ADMIN workflow in superadmin

Mapping candidates:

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

Full workflow and failure/recovery paths are unverified.

```mermaid
flowchart TD
 A[Role caller] --> B[Security checks]
 B --> C[Controller mapping]
 C --> D[Operation detail requires method audit]
```
