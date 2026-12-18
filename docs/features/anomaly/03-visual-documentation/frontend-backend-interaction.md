# anomaly frontend/backend evidence

Mapping declarations:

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

Frontend candidates:

- frontend\app\admin\referral\anomaly.api.js
- frontend\app\admin\referral\anomaly.css
- frontend\app\admin\referral\anomaly.html
- frontend\app\admin\referral\anomaly.js
- frontend\tests\referral-anomaly.test.mjs

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as anomaly controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
