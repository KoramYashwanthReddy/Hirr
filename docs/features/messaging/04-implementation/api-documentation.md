# messaging mapping source index

Mapping source lines 17, not unique endpoint count.

- src/main/java/com/hyrrapp/modules/messaging/reliability/controller/SuperAdminMessagingReliabilityController.java:L32 — @RequestMapping({"/api/v1/admin/messaging", "/api/super-admin/messaging"})
- src/main/java/com/hyrrapp/modules/messaging/reliability/controller/SuperAdminMessagingReliabilityController.java:L45 — @GetMapping("/summary")
- src/main/java/com/hyrrapp/modules/messaging/reliability/controller/SuperAdminMessagingReliabilityController.java:L53 — @GetMapping("/dlq")
- src/main/java/com/hyrrapp/modules/messaging/reliability/controller/SuperAdminMessagingReliabilityController.java:L65 — @GetMapping("/dlq/{id}")
- src/main/java/com/hyrrapp/modules/messaging/reliability/controller/SuperAdminMessagingReliabilityController.java:L71 — @PostMapping("/dlq/{id}/quarantine")
- src/main/java/com/hyrrapp/modules/messaging/reliability/controller/SuperAdminMessagingReliabilityController.java:L82 — @PostMapping("/dlq/{id}/discard")
- src/main/java/com/hyrrapp/modules/messaging/reliability/controller/SuperAdminMessagingReliabilityController.java:L95 — @PostMapping("/dlq/{id}/preview-replay")
- src/main/java/com/hyrrapp/modules/messaging/reliability/controller/SuperAdminMessagingReliabilityController.java:L104 — @PostMapping("/dlq/{id}/replay")
- src/main/java/com/hyrrapp/modules/messaging/reliability/controller/SuperAdminMessagingReliabilityController.java:L114 — @PostMapping("/dlq/batch-replay")
- src/main/java/com/hyrrapp/modules/messaging/reliability/controller/SuperAdminMessagingReliabilityController.java:L125 — @GetMapping("/backpressure")
- src/main/java/com/hyrrapp/modules/messaging/reliability/controller/SuperAdminMessagingReliabilityController.java:L131 — @PostMapping("/backpressure/pause")
- src/main/java/com/hyrrapp/modules/messaging/reliability/controller/SuperAdminMessagingReliabilityController.java:L142 — @PostMapping("/backpressure/resume")
- src/main/java/com/hyrrapp/modules/messaging/reliability/controller/SuperAdminMessagingReliabilityController.java:L154 — @PostMapping("/reconciliation/trigger")
- src/main/java/com/hyrrapp/modules/messaging/reliability/controller/SuperAdminMessagingReliabilityController.java:L163 — @GetMapping("/reconciliation/runs")
- src/main/java/com/hyrrapp/modules/messaging/reliability/controller/SuperAdminMessagingReliabilityController.java:L172 — @GetMapping("/reconciliation/runs/{runId}")
- src/main/java/com/hyrrapp/modules/messaging/reliability/controller/SuperAdminMessagingReliabilityController.java:L178 — @GetMapping("/reconciliation/runs/{runId}/items")
- src/main/java/com/hyrrapp/modules/messaging/reliability/controller/SuperAdminMessagingReliabilityController.java:L184 — @PostMapping("/reconciliation/items/{itemId}/repair")

DTO candidates:

- src/main/java/com/hyrrapp/modules/messaging/reliability/dto/BackpressureStatusDto.java
- src/main/java/com/hyrrapp/modules/messaging/reliability/dto/DeadLetterMessageDto.java
- src/main/java/com/hyrrapp/modules/messaging/reliability/dto/MessagingReliabilitySummaryDto.java
- src/main/java/com/hyrrapp/modules/messaging/reliability/dto/ReconciliationItemDto.java
- src/main/java/com/hyrrapp/modules/messaging/reliability/dto/ReconciliationRunDto.java
- src/main/java/com/hyrrapp/modules/messaging/reliability/dto/ReconciliationTriggerRequest.java
- src/main/java/com/hyrrapp/modules/messaging/reliability/dto/ReplayRequest.java
- src/main/java/com/hyrrapp/modules/messaging/reliability/dto/ReplayResultDto.java
