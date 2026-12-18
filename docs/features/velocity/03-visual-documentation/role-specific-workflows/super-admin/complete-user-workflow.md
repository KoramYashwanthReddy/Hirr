# SUPER_ADMIN workflow in velocity

Mapping candidates:

- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L41 — @PostMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L62 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L82 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L91 — @PostMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L101 — @PutMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L112 — @PatchMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L127 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L136 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L162 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L184 — @PostMapping({"[api-route-redacted]", "[api-route-redacted]"})

Full workflow and failure/recovery paths are unverified.

```mermaid
flowchart TD
 A[Role caller] --> B[Security checks]
 B --> C[Controller mapping]
 C --> D[Operation detail requires method audit]
```
