# messaging frontend/backend evidence

Mapping declarations:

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

Frontend candidates:

- frontend\app\superadmin\messaging\index.html
- frontend\app\superadmin\messaging\messaging.api.js
- frontend\app\superadmin\messaging\messaging.css
- frontend\app\superadmin\messaging\messaging.js
- frontend\app\user\messaging\index.html
- frontend\app\user\messaging\messaging.api.js
- frontend\app\user\messaging\messaging.html
- frontend\app\user\messaging\messaging.js

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as messaging controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
