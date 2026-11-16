# automation mapping source index

Mapping source lines 39, not unique endpoint count.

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
- src/main/java/com/hyrrapp/modules/automation/controller/WorkflowController.java:L138 — @PostMapping("/{id}/lifecycle")
- src/main/java/com/hyrrapp/modules/automation/controller/WorkflowController.java:L147 — @PostMapping("/{id}/submit-approval")
- src/main/java/com/hyrrapp/modules/automation/controller/WorkflowController.java:L158 — @PostMapping("/{id}/approve")
- src/main/java/com/hyrrapp/modules/automation/controller/WorkflowController.java:L169 — @PostMapping("/{id}/publish")
- src/main/java/com/hyrrapp/modules/automation/controller/WorkflowController.java:L179 — @PostMapping("/{id}/retire")
- src/main/java/com/hyrrapp/modules/automation/controller/WorkflowController.java:L192 — @PostMapping("/{id}/dry-run")
- src/main/java/com/hyrrapp/modules/automation/controller/WorkflowController.java:L206 — @PostMapping("/dry-run")
- src/main/java/com/hyrrapp/modules/automation/controller/WorkflowController.java:L219 — @GetMapping("/emergency/status")
- src/main/java/com/hyrrapp/modules/automation/controller/WorkflowController.java:L228 — @PostMapping("/emergency/control")
- src/main/java/com/hyrrapp/modules/automation/controller/WorkflowController.java:L240 — @GetMapping("/emergency/audit")
- src/main/java/com/hyrrapp/modules/automation/controller/WorkflowController.java:L251 — @GetMapping("/{id}/executions")
- src/main/java/com/hyrrapp/modules/automation/controller/WorkflowController.java:L259 — @GetMapping("/{id}/executions/{executionId}")
- src/main/java/com/hyrrapp/modules/automation/controller/WorkflowController.java:L268 — @PostMapping("/{id}/executions/{executionId}/retry")
- src/main/java/com/hyrrapp/modules/automation/controller/WorkflowController.java:L277 — @PostMapping("/{id}/executions/{executionId}/cancel")

DTO candidates:

- src/main/java/com/hyrrapp/modules/automation/dto/AutomationExecutionResponse.java
- src/main/java/com/hyrrapp/modules/automation/dto/AutomationRuleRequest.java
- src/main/java/com/hyrrapp/modules/automation/dto/AutomationRuleResponse.java
- src/main/java/com/hyrrapp/modules/automation/dto/AutomationStatsDto.java
- src/main/java/com/hyrrapp/modules/automation/dto/ConditionEvaluationDetailDto.java
- src/main/java/com/hyrrapp/modules/automation/dto/EmergencyControlStatusDto.java
- src/main/java/com/hyrrapp/modules/automation/dto/OutboxEventResponse.java
- src/main/java/com/hyrrapp/modules/automation/dto/UpdateEmergencyControlRequest.java
- src/main/java/com/hyrrapp/modules/automation/dto/WorkflowDryRunRequest.java
- src/main/java/com/hyrrapp/modules/automation/dto/WorkflowDryRunResultDto.java
- src/main/java/com/hyrrapp/modules/automation/dto/WorkflowLifecycleTransitionRequest.java
- src/main/java/com/hyrrapp/modules/automation/dto/WorkflowRequest.java
- src/main/java/com/hyrrapp/modules/automation/dto/WorkflowResponse.java
