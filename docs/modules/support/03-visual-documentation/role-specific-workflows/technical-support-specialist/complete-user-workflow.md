# TECHNICAL_SUPPORT_SPECIALIST workflow in support

Mapping candidates:

- src/main/java/com/hyrrapp/modules/support/admin/controller/SupportAdminConfigurationController.java:L19 — @RequestMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/support/admin/controller/SupportAdminConfigurationController.java:L26 — @GetMapping("/overview")
- src/main/java/com/hyrrapp/modules/support/admin/controller/SupportAdminConfigurationController.java:L35 — @GetMapping("/domains")
- src/main/java/com/hyrrapp/modules/support/admin/controller/SupportAdminConfigurationController.java:L44 — @GetMapping("/domains/{domainCode}")
- src/main/java/com/hyrrapp/modules/support/admin/controller/SupportAdminConfigurationController.java:L55 — @PostMapping("/validate")
- src/main/java/com/hyrrapp/modules/support/admin/controller/SupportAdminConfigurationController.java:L67 — @PostMapping("/operations")
- src/main/java/com/hyrrapp/modules/support/admin/controller/SupportAdminConfigurationController.java:L79 — @GetMapping("/audit")
- src/main/java/com/hyrrapp/modules/support/agent/workspace/controller/AgentWorkspaceController.java:L28 — @RequestMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/support/agent/workspace/controller/AgentWorkspaceController.java:L36 — @GetMapping("/inbox")
- src/main/java/com/hyrrapp/modules/support/agent/workspace/controller/AgentWorkspaceController.java:L85 — @GetMapping("/inbox/counts")
- src/main/java/com/hyrrapp/modules/support/agent/workspace/controller/AgentWorkspaceController.java:L108 — @GetMapping("/tickets/{reference}")
- src/main/java/com/hyrrapp/modules/support/agent/workspace/controller/AgentWorkspaceController.java:L133 — @GetMapping("/tickets/{reference}/history")
- src/main/java/com/hyrrapp/modules/support/ai/controller/AiConfigurationAdminController.java:L21 — @RequestMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/support/ai/controller/AiConfigurationAdminController.java:L28 — @GetMapping("/providers")
- src/main/java/com/hyrrapp/modules/support/ai/controller/AiConfigurationAdminController.java:L34 — @GetMapping("/providers/{providerId}")
- src/main/java/com/hyrrapp/modules/support/ai/controller/AiConfigurationAdminController.java:L40 — @PutMapping("/providers/{providerId}")
- src/main/java/com/hyrrapp/modules/support/ai/controller/AiConfigurationAdminController.java:L51 — @PostMapping("/providers/{providerId}/diagnostic")
- src/main/java/com/hyrrapp/modules/support/ai/controller/AiConfigurationAdminController.java:L62 — @GetMapping("/privacy-policies")
- src/main/java/com/hyrrapp/modules/support/ai/controller/AiConfigurationAdminController.java:L68 — @GetMapping("/privacy-policies/{policyCode}")
- src/main/java/com/hyrrapp/modules/support/ai/controller/AiConfigurationAdminController.java:L74 — @PutMapping("/privacy-policies/{policyCode}")
- src/main/java/com/hyrrapp/modules/support/ai/controller/AiConfigurationAdminController.java:L86 — @GetMapping("/usage")
- src/main/java/com/hyrrapp/modules/support/ai/controller/AiConfigurationAdminController.java:L96 — @GetMapping("/metrics")
- src/main/java/com/hyrrapp/modules/support/ai/controller/AiExecutionController.java:L17 — @RequestMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/support/ai/controller/AiExecutionController.java:L23 — @PostMapping("/execute")
- src/main/java/com/hyrrapp/modules/support/ai/evaluation/controller/AiEvaluationGovernanceController.java:L22 — @RequestMapping("[api-route-redacted]")

Full workflow and failure/recovery paths are unverified.

```mermaid
flowchart TD
 A[Role caller] --> B[Security checks]
 B --> C[Controller mapping]
 C --> D[Operation detail requires method audit]
```
