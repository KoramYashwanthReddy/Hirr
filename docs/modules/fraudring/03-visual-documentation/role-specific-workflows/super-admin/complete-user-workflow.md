# SUPER_ADMIN workflow in fraudring

Mapping candidates:

- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L22 — @RequestMapping("/api/v1/admin/referral-fraud-rings")
- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L33 — @PostMapping("/analyze")
- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L48 — @GetMapping("/clusters")
- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L62 — @GetMapping("/clusters/{id}")
- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L72 — @PatchMapping("/clusters/{id}/status")
- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L87 — @GetMapping("/runs")
- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L97 — @GetMapping("/runs/{runRef}")
- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L107 — @GetMapping("/metrics")

Full workflow and failure/recovery paths are unverified.

```mermaid
flowchart TD
 A[Role caller] --> B[Security checks]
 B --> C[Controller mapping]
 C --> D[Operation detail requires method audit]
```
