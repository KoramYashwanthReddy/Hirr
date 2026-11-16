# COMPANY_ADMIN permission evidence in billing

- src/main/java/com/hyrrapp/modules/billing/policy/controller/SubscriptionPolicyController.java:L56 @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'RECRUITER', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/policy/controller/SubscriptionPolicyController.java:L72 @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/policy/controller/SubscriptionPolicyController.java:L89 @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/policy/controller/SubscriptionPolicyController.java:L107 @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/policy/controller/SubscriptionPolicyController.java:L126 @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'SUPER_ADMIN')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
