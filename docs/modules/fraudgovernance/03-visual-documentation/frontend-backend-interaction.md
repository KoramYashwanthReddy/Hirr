# fraudgovernance frontend/backend evidence

Mapping declarations:

- src/main/java/com/hyrrapp/modules/fraudgovernance/controller/FraudRuleGovernanceController.java:L21 — @RequestMapping("/api/v1/admin/referral-fraud-governance")
- src/main/java/com/hyrrapp/modules/fraudgovernance/controller/FraudRuleGovernanceController.java:L32 — @GetMapping("/rules")
- src/main/java/com/hyrrapp/modules/fraudgovernance/controller/FraudRuleGovernanceController.java:L43 — @GetMapping("/rules/{ruleCode}")
- src/main/java/com/hyrrapp/modules/fraudgovernance/controller/FraudRuleGovernanceController.java:L52 — @PostMapping("/rules")
- src/main/java/com/hyrrapp/modules/fraudgovernance/controller/FraudRuleGovernanceController.java:L65 — @PostMapping("/rules/{ruleCode}/versions")
- src/main/java/com/hyrrapp/modules/fraudgovernance/controller/FraudRuleGovernanceController.java:L75 — @GetMapping("/rules/{ruleCode}/versions/{versionNumber}")
- src/main/java/com/hyrrapp/modules/fraudgovernance/controller/FraudRuleGovernanceController.java:L85 — @GetMapping("/rules/{ruleCode}/compare")
- src/main/java/com/hyrrapp/modules/fraudgovernance/controller/FraudRuleGovernanceController.java:L100 — @PostMapping("/rules/{ruleCode}/versions/{versionNumber}/validate")
- src/main/java/com/hyrrapp/modules/fraudgovernance/controller/FraudRuleGovernanceController.java:L111 — @PostMapping("/rules/{ruleCode}/versions/{versionNumber}/submit")
- src/main/java/com/hyrrapp/modules/fraudgovernance/controller/FraudRuleGovernanceController.java:L121 — @PostMapping("/rules/{ruleCode}/versions/{versionNumber}/approve")
- src/main/java/com/hyrrapp/modules/fraudgovernance/controller/FraudRuleGovernanceController.java:L136 — @PostMapping("/rules/{ruleCode}/versions/{versionNumber}/activate")
- src/main/java/com/hyrrapp/modules/fraudgovernance/controller/FraudRuleGovernanceController.java:L147 — @PostMapping("/rules/{ruleCode}/rollback")
- src/main/java/com/hyrrapp/modules/fraudgovernance/controller/FraudRuleGovernanceController.java:L157 — @PostMapping("/rules/{ruleCode}/calibrate")
- src/main/java/com/hyrrapp/modules/fraudgovernance/controller/FraudRuleGovernanceController.java:L171 — @GetMapping("/effectiveness")
- src/main/java/com/hyrrapp/modules/fraudgovernance/controller/FraudRuleGovernanceController.java:L181 — @GetMapping("/monitoring-events")
- src/main/java/com/hyrrapp/modules/fraudgovernance/controller/FraudRuleGovernanceController.java:L190 — @GetMapping("/metrics")

Frontend candidates:

- frontend\tests\referral-fraud-governance.test.mjs

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as fraudgovernance controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
