# fraudqueue mapping source index

Mapping source lines 15, not unique endpoint count.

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

DTO candidates:

- src/main/java/com/hyrrapp/modules/fraudqueue/dto/AddNoteRequest.java
- src/main/java/com/hyrrapp/modules/fraudqueue/dto/ApproveEnforcementRequest.java
- src/main/java/com/hyrrapp/modules/fraudqueue/dto/AssignCaseRequest.java
- src/main/java/com/hyrrapp/modules/fraudqueue/dto/CaseAlertDto.java
- src/main/java/com/hyrrapp/modules/fraudqueue/dto/CaseDecisionDto.java
- src/main/java/com/hyrrapp/modules/fraudqueue/dto/CaseNoteDto.java
- src/main/java/com/hyrrapp/modules/fraudqueue/dto/CreateCaseRequest.java
- src/main/java/com/hyrrapp/modules/fraudqueue/dto/EnforcementActionDto.java
- src/main/java/com/hyrrapp/modules/fraudqueue/dto/FraudQueueMetricsDto.java
- src/main/java/com/hyrrapp/modules/fraudqueue/dto/FraudQueuePolicyDto.java
- src/main/java/com/hyrrapp/modules/fraudqueue/dto/InvestigationCaseDetailDto.java
- src/main/java/com/hyrrapp/modules/fraudqueue/dto/InvestigationCaseDto.java
- src/main/java/com/hyrrapp/modules/fraudqueue/dto/ProposeEnforcementRequest.java
- src/main/java/com/hyrrapp/modules/fraudqueue/dto/RecordDecisionRequest.java
- src/main/java/com/hyrrapp/modules/fraudqueue/dto/RejectEnforcementRequest.java
- src/main/java/com/hyrrapp/modules/fraudqueue/dto/RevokeEnforcementRequest.java
- src/main/java/com/hyrrapp/modules/fraudqueue/dto/UpdateCaseStatusRequest.java
