# SUPER_ADMIN workflow in anomaly

Mapping candidates:

- src/main/java/com/hyrrapp/modules/anomaly/controller/ReferralAnomalyController.java:L34 — @PostMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/anomaly/controller/ReferralAnomalyController.java:L63 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/anomaly/controller/ReferralAnomalyController.java:L83 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/anomaly/controller/ReferralAnomalyController.java:L92 — @PostMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/anomaly/controller/ReferralAnomalyController.java:L102 — @PutMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/anomaly/controller/ReferralAnomalyController.java:L113 — @PatchMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/anomaly/controller/ReferralAnomalyController.java:L128 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/anomaly/controller/ReferralAnomalyController.java:L150 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/anomaly/controller/ReferralAnomalyController.java:L159 — @PostMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/anomaly/controller/ReferralAnomalyController.java:L172 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/anomaly/controller/ReferralAnomalyController.java:L192 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})

Full workflow and failure/recovery paths are unverified.

```mermaid
flowchart TD
 A[Role caller] --> B[Security checks]
 B --> C[Controller mapping]
 C --> D[Operation detail requires method audit]
```
