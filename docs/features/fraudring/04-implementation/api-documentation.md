# fraudring mapping source index

Mapping source lines 8, not unique endpoint count.

- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L22 — @RequestMapping("/api/v1/admin/referral-fraud-rings")
- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L33 — @PostMapping("/analyze")
- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L48 — @GetMapping("/clusters")
- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L62 — @GetMapping("/clusters/{id}")
- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L72 — @PatchMapping("/clusters/{id}/status")
- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L87 — @GetMapping("/runs")
- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L97 — @GetMapping("/runs/{runRef}")
- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L107 — @GetMapping("/metrics")

DTO candidates:

- src/main/java/com/hyrrapp/modules/fraudring/dto/FraudRingAnalysisRunDto.java
- src/main/java/com/hyrrapp/modules/fraudring/dto/FraudRingClusterDetailDto.java
- src/main/java/com/hyrrapp/modules/fraudring/dto/FraudRingClusterDto.java
- src/main/java/com/hyrrapp/modules/fraudring/dto/FraudRingEvidenceDto.java
- src/main/java/com/hyrrapp/modules/fraudring/dto/FraudRingMemberDto.java
- src/main/java/com/hyrrapp/modules/fraudring/dto/FraudRingMetricsDto.java
- src/main/java/com/hyrrapp/modules/fraudring/dto/GraphEdgeDto.java
- src/main/java/com/hyrrapp/modules/fraudring/dto/GraphNodeDto.java
- src/main/java/com/hyrrapp/modules/fraudring/dto/TriggerAnalysisRequest.java
- src/main/java/com/hyrrapp/modules/fraudring/dto/UpdateClusterStatusRequest.java
