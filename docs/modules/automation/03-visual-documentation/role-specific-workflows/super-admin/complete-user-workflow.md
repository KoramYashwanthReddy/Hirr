# SUPER_ADMIN workflow in automation

Mapping candidates:

- src/main/java/com/hyrrapp/modules/automation/controller/AdminAutomationController.java:L31 — @RequestMapping({"/api/admin/automations", "/api/admin/automation", "/api/app/admin/automations", "/api/app/admin/automation", "/api/super-admin/automations", "/api/super-admin/automation", "/api/super-admin/automation/rules", "/api/superadmin/automations", "/api/superadmin/automation"})
- src/main/java/com/hyrrapp/modules/automation/controller/AdminAutomationController.java:L38 — @GetMapping
- src/main/java/com/hyrrapp/modules/automation/controller/AdminAutomationController.java:L44 — @GetMapping("/stats")
- src/main/java/com/hyrrapp/modules/automation/controller/AdminAutomationController.java:L50 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/automation/controller/AdminAutomationController.java:L56 — @PostMapping
- src/main/java/com/hyrrapp/modules/automation/controller/AdminAutomationController.java:L62 — @PutMapping("/{id}")
- src/main/java/com/hyrrapp/modules/automation/controller/AdminAutomationController.java:L68 — @PostMapping("/{id}/enable")
- src/main/java/com/hyrrapp/modules/automation/controller/AdminAutomationController.java:L74 — @PostMapping("/{id}/disable")
- src/main/java/com/hyrrapp/modules/automation/controller/AdminAutomationController.java:L80 — @PostMapping("/{id}/toggle")
- src/main/java/com/hyrrapp/modules/automation/controller/AdminAutomationController.java:L86 — @DeleteMapping("/{id}")
- src/main/java/com/hyrrapp/modules/automation/controller/AdminAutomationController.java:L92 — @GetMapping("/executions")
- src/main/java/com/hyrrapp/modules/automation/controller/AdminAutomationController.java:L100 — @PostMapping("/executions/{id}/retry")
- src/main/java/com/hyrrapp/modules/automation/controller/WorkflowController.java:L26 — @RequestMapping("/api/v1/workflows")
- src/main/java/com/hyrrapp/modules/automation/controller/WorkflowController.java:L51 — @GetMapping("/catalog")
- src/main/java/com/hyrrapp/modules/automation/controller/WorkflowController.java:L61 — @GetMapping
- src/main/java/com/hyrrapp/modules/automation/controller/WorkflowController.java:L67 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/automation/controller/WorkflowController.java:L73 — @PostMapping
- src/main/java/com/hyrrapp/modules/automation/controller/WorkflowController.java:L83 — @PutMapping("/{id}")
- src/main/java/com/hyrrapp/modules/automation/controller/WorkflowController.java:L92 — @PostMapping("/validate")
- src/main/java/com/hyrrapp/modules/automation/controller/WorkflowController.java:L98 — @PostMapping("/{id}/validate")
- src/main/java/com/hyrrapp/modules/automation/controller/WorkflowController.java:L106 — @PostMapping("/{id}/activate")
- src/main/java/com/hyrrapp/modules/automation/controller/WorkflowController.java:L112 — @PostMapping("/{id}/pause")
- src/main/java/com/hyrrapp/modules/automation/controller/WorkflowController.java:L118 — @PostMapping("/{id}/resume")
- src/main/java/com/hyrrapp/modules/automation/controller/WorkflowController.java:L124 — @PostMapping("/{id}/disable")
- src/main/java/com/hyrrapp/modules/automation/controller/WorkflowController.java:L130 — @PostMapping("/{id}/archive")

Full workflow and failure/recovery paths are unverified.

```mermaid
flowchart TD
 A[Role caller] --> B[Security checks]
 B --> C[Controller mapping]
 C --> D[Operation detail requires method audit]
```
