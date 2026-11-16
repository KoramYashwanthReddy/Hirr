# Business requirement evidence: fraudring

No authoritative product requirements were verified. Controller mappings below are implementation evidence, not business intent.

- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L22 — @RequestMapping("/api/v1/admin/referral-fraud-rings")
- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L33 — @PostMapping("/analyze")
- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L48 — @GetMapping("/clusters")
- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L62 — @GetMapping("/clusters/{id}")
- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L72 — @PatchMapping("/clusters/{id}/status")
- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L87 — @GetMapping("/runs")
- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L97 — @GetMapping("/runs/{runRef}")
- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L107 — @GetMapping("/metrics")
