# COMPANY_OWNER workflow in integration

Mapping candidates:

- src/main/java/com/hyrrapp/modules/integration/ai/OpenAiScreeningController.java:L22 — @RequestMapping("/api/v1/integrations/instances/{instanceId}/ai")
- src/main/java/com/hyrrapp/modules/integration/ai/OpenAiScreeningController.java:L29 — @PostMapping("/screen")
- src/main/java/com/hyrrapp/modules/integration/alerts/controller/IntegrationAlertController.java:L23 — @RequestMapping("/api/v1/integrations/alerts")
- src/main/java/com/hyrrapp/modules/integration/alerts/controller/IntegrationAlertController.java:L30 — @GetMapping("/metrics")
- src/main/java/com/hyrrapp/modules/integration/alerts/controller/IntegrationAlertController.java:L38 — @GetMapping
- src/main/java/com/hyrrapp/modules/integration/alerts/controller/IntegrationAlertController.java:L57 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/integration/alerts/controller/IntegrationAlertController.java:L66 — @PostMapping("/{id}/acknowledge")
- src/main/java/com/hyrrapp/modules/integration/alerts/controller/IntegrationAlertController.java:L76 — @PostMapping("/{id}/resolve")
- src/main/java/com/hyrrapp/modules/integration/alerts/controller/IntegrationAlertController.java:L86 — @GetMapping("/rules")
- src/main/java/com/hyrrapp/modules/integration/alerts/controller/IntegrationAlertController.java:L94 — @PostMapping("/rules")
- src/main/java/com/hyrrapp/modules/integration/alerts/controller/IntegrationAlertController.java:L103 — @PutMapping("/rules/{ruleId}")
- src/main/java/com/hyrrapp/modules/integration/alerts/controller/IntegrationAlertController.java:L113 — @PatchMapping("/rules/{ruleId}/toggle")
- src/main/java/com/hyrrapp/modules/integration/alerts/controller/IntegrationAlertController.java:L122 — @DeleteMapping("/rules/{ruleId}")
- src/main/java/com/hyrrapp/modules/integration/alerts/controller/IntegrationAlertController.java:L132 — @PostMapping("/evaluate")
- src/main/java/com/hyrrapp/modules/integration/alerts/controller/IntegrationAlertController.java:L140 — @GetMapping("/notifications")
- src/main/java/com/hyrrapp/modules/integration/analytics/controller/IntegrationAnalyticsController.java:L21 — @RequestMapping("/api/v1/integrations/analytics")
- src/main/java/com/hyrrapp/modules/integration/analytics/controller/IntegrationAnalyticsController.java:L27 — @GetMapping("/overview")
- src/main/java/com/hyrrapp/modules/integration/analytics/controller/IntegrationAnalyticsController.java:L38 — @GetMapping("/timeseries")
- src/main/java/com/hyrrapp/modules/integration/analytics/controller/IntegrationAnalyticsController.java:L49 — @GetMapping("/webhooks")
- src/main/java/com/hyrrapp/modules/integration/analytics/controller/IntegrationAnalyticsController.java:L60 — @GetMapping("/workflows")
- src/main/java/com/hyrrapp/modules/integration/analytics/controller/IntegrationAnalyticsController.java:L71 — @GetMapping("/eventbus")
- src/main/java/com/hyrrapp/modules/integration/analytics/controller/IntegrationAnalyticsController.java:L82 — @GetMapping("/providers")
- src/main/java/com/hyrrapp/modules/integration/analytics/controller/IntegrationAnalyticsController.java:L92 — @GetMapping("/export")
- src/main/java/com/hyrrapp/modules/integration/apikey/controller/PlatformApiKeyController.java:L24 — @RequestMapping("/api/v1/integrations/api-keys")
- src/main/java/com/hyrrapp/modules/integration/apikey/controller/PlatformApiKeyController.java:L33 — @PostMapping

Full workflow and failure/recovery paths are unverified.

```mermaid
flowchart TD
 A[Role caller] --> B[Security checks]
 B --> C[Controller mapping]
 C --> D[Operation detail requires method audit]
```
