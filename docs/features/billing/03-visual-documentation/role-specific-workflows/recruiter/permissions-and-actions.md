# RECRUITER permission evidence in billing

- src/main/java/com/hyrrapp/modules/billing/policy/controller/SubscriptionPolicyController.java:L56 @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'RECRUITER', 'SUPER_ADMIN')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
