# RECRUITER — billing

Status IMPLEMENTED_UNVERIFIED. Present in global Role enum.

Evidence:

- src/main/java/com/hyrrapp/modules/billing/policy/controller/SubscriptionPolicyController.java:L56 @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'RECRUITER', 'SUPER_ADMIN')")
