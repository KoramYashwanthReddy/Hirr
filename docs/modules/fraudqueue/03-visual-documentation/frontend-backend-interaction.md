# fraudqueue frontend/backend evidence

Mapping declarations:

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

Frontend candidates:

- No matching source evidence found by this inventory scan.

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as fraudqueue controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
