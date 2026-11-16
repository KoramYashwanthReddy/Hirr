# fraudring frontend/backend evidence

Mapping declarations:

- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L22 — @RequestMapping("/api/v1/admin/referral-fraud-rings")
- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L33 — @PostMapping("/analyze")
- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L48 — @GetMapping("/clusters")
- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L62 — @GetMapping("/clusters/{id}")
- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L72 — @PatchMapping("/clusters/{id}/status")
- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L87 — @GetMapping("/runs")
- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L97 — @GetMapping("/runs/{runRef}")
- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L107 — @GetMapping("/metrics")

Frontend candidates:

- frontend\app\admin\referral\fraud-rings.api.js
- frontend\app\admin\referral\fraud-rings.css
- frontend\app\admin\referral\fraud-rings.html
- frontend\app\admin\referral\fraud-rings.js
- frontend\tests\referral-fraud-rings.test.mjs

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as fraudring controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
