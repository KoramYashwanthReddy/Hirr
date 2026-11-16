# anomaly frontend/backend evidence

Mapping declarations:

- src/main/java/com/hyrrapp/modules/anomaly/controller/ReferralAnomalyController.java:L34 — @PostMapping({"/api/v1/referrals/anomalies/evaluate", "/api/referrals/anomalies/evaluate"})
- src/main/java/com/hyrrapp/modules/anomaly/controller/ReferralAnomalyController.java:L63 — @GetMapping({"/api/v1/admin/referral-anomalies/rules", "/api/admin/referral-anomalies/rules"})
- src/main/java/com/hyrrapp/modules/anomaly/controller/ReferralAnomalyController.java:L83 — @GetMapping({"/api/v1/admin/referral-anomalies/rules/{ruleId}", "/api/admin/referral-anomalies/rules/{ruleId}"})
- src/main/java/com/hyrrapp/modules/anomaly/controller/ReferralAnomalyController.java:L92 — @PostMapping({"/api/v1/admin/referral-anomalies/rules", "/api/admin/referral-anomalies/rules"})
- src/main/java/com/hyrrapp/modules/anomaly/controller/ReferralAnomalyController.java:L102 — @PutMapping({"/api/v1/admin/referral-anomalies/rules/{ruleId}", "/api/admin/referral-anomalies/rules/{ruleId}"})
- src/main/java/com/hyrrapp/modules/anomaly/controller/ReferralAnomalyController.java:L113 — @PatchMapping({"/api/v1/admin/referral-anomalies/rules/{ruleId}/status", "/api/admin/referral-anomalies/rules/{ruleId}/status"})
- src/main/java/com/hyrrapp/modules/anomaly/controller/ReferralAnomalyController.java:L128 — @GetMapping({"/api/v1/admin/referral-anomalies/findings", "/api/admin/referral-anomalies/findings"})
- src/main/java/com/hyrrapp/modules/anomaly/controller/ReferralAnomalyController.java:L150 — @GetMapping({"/api/v1/admin/referral-anomalies/findings/{findingId}", "/api/admin/referral-anomalies/findings/{findingId}"})
- src/main/java/com/hyrrapp/modules/anomaly/controller/ReferralAnomalyController.java:L159 — @PostMapping({"/api/v1/admin/referral-anomalies/findings/{findingId}/review", "/api/admin/referral-anomalies/findings/{findingId}/review"})
- src/main/java/com/hyrrapp/modules/anomaly/controller/ReferralAnomalyController.java:L172 — @GetMapping({"/api/v1/admin/referral-anomalies/observations", "/api/admin/referral-anomalies/observations"})
- src/main/java/com/hyrrapp/modules/anomaly/controller/ReferralAnomalyController.java:L192 — @GetMapping({"/api/v1/admin/referral-anomalies/metrics", "/api/admin/referral-anomalies/metrics"})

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
