# SUPER_ADMIN workflow in velocity

Mapping candidates:

- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L41 — @PostMapping({"/api/v1/referrals/velocity/check", "/api/referrals/velocity/check"})
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L62 — @GetMapping({"/api/v1/admin/referral-velocity/policies", "/api/admin/referral-velocity/policies"})
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L82 — @GetMapping({"/api/v1/admin/referral-velocity/policies/{policyId}", "/api/admin/referral-velocity/policies/{policyId}"})
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L91 — @PostMapping({"/api/v1/admin/referral-velocity/policies", "/api/admin/referral-velocity/policies"})
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L101 — @PutMapping({"/api/v1/admin/referral-velocity/policies/{policyId}", "/api/admin/referral-velocity/policies/{policyId}"})
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L112 — @PatchMapping({"/api/v1/admin/referral-velocity/policies/{policyId}/status", "/api/admin/referral-velocity/policies/{policyId}/status"})
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L127 — @GetMapping({"/api/v1/admin/referral-velocity/metrics", "/api/admin/referral-velocity/metrics"})
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L136 — @GetMapping({"/api/v1/admin/referral-velocity/events", "/api/admin/referral-velocity/events"})
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L162 — @GetMapping({"/api/v1/admin/referral-velocity/enforcements", "/api/admin/referral-velocity/enforcements"})
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L184 — @PostMapping({"/api/v1/admin/referral-velocity/enforcements/{id}/release", "/api/admin/referral-velocity/enforcements/{id}/release"})

Full workflow and failure/recovery paths are unverified.

```mermaid
flowchart TD
 A[Role caller] --> B[Security checks]
 B --> C[Controller mapping]
 C --> D[Operation detail requires method audit]
```
