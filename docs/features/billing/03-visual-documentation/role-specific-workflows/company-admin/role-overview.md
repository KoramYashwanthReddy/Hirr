# COMPANY_ADMIN — billing

Status IMPLEMENTED_UNVERIFIED. Present in global Role enum.

Evidence:

- src/main/java/com/hyrrapp/modules/billing/policy/controller/SubscriptionPolicyController.java:L56 @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'RECRUITER', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/policy/controller/SubscriptionPolicyController.java:L72 @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/policy/controller/SubscriptionPolicyController.java:L89 @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/policy/controller/SubscriptionPolicyController.java:L107 @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/billing/policy/controller/SubscriptionPolicyController.java:L126 @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'SUPER_ADMIN')")
