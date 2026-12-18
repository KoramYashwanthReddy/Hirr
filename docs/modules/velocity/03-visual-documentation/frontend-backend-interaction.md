# velocity frontend/backend evidence

Mapping declarations:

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

Frontend candidates:

- frontend\app\admin\referral\velocity.api.js
- frontend\app\admin\referral\velocity.css
- frontend\app\admin\referral\velocity.html
- frontend\app\admin\referral\velocity.js
- frontend\tests\referral-velocity.test.mjs

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as velocity controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
