# COMPANY_ADMIN workflow in fraudqueue

Mapping candidates:

- src/main/java/com/hyrrapp/modules/fraudqueue/controller/FraudReviewQueueController.java:L24 — @RequestMapping("/api/v1/admin/referral-fraud-queue")
- src/main/java/com/hyrrapp/modules/fraudqueue/controller/FraudReviewQueueController.java:L35 — @PostMapping("/cases")
- src/main/java/com/hyrrapp/modules/fraudqueue/controller/FraudReviewQueueController.java:L45 — @GetMapping("/cases")
- src/main/java/com/hyrrapp/modules/fraudqueue/controller/FraudReviewQueueController.java:L57 — @GetMapping("/cases/{caseRef}")
- src/main/java/com/hyrrapp/modules/fraudqueue/controller/FraudReviewQueueController.java:L67 — @PostMapping("/cases/{caseRef}/assign")
- src/main/java/com/hyrrapp/modules/fraudqueue/controller/FraudReviewQueueController.java:L78 — @PatchMapping("/cases/{caseRef}/status")
- src/main/java/com/hyrrapp/modules/fraudqueue/controller/FraudReviewQueueController.java:L93 — @PostMapping("/cases/{caseRef}/notes")
- src/main/java/com/hyrrapp/modules/fraudqueue/controller/FraudReviewQueueController.java:L108 — @PostMapping("/cases/{caseRef}/decisions")
- src/main/java/com/hyrrapp/modules/fraudqueue/controller/FraudReviewQueueController.java:L123 — @PostMapping("/cases/{caseRef}/enforcements")
- src/main/java/com/hyrrapp/modules/fraudqueue/controller/FraudReviewQueueController.java:L134 — @PostMapping("/enforcements/{actionRef}/approve")
- src/main/java/com/hyrrapp/modules/fraudqueue/controller/FraudReviewQueueController.java:L145 — @PostMapping("/enforcements/{actionRef}/reject")
- src/main/java/com/hyrrapp/modules/fraudqueue/controller/FraudReviewQueueController.java:L156 — @PostMapping("/enforcements/{actionRef}/revoke")
- src/main/java/com/hyrrapp/modules/fraudqueue/controller/FraudReviewQueueController.java:L167 — @GetMapping("/enforcements")
- src/main/java/com/hyrrapp/modules/fraudqueue/controller/FraudReviewQueueController.java:L182 — @GetMapping("/metrics")
- src/main/java/com/hyrrapp/modules/fraudqueue/controller/FraudReviewQueueController.java:L191 — @GetMapping("/policies")

Full workflow and failure/recovery paths are unverified.

```mermaid
flowchart TD
 A[Role caller] --> B[Security checks]
 B --> C[Controller mapping]
 C --> D[Operation detail requires method audit]
```
