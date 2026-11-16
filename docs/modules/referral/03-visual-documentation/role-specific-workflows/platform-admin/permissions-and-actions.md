# PLATFORM_ADMIN permission evidence in referral

- src/main/java/com/hyrrapp/modules/referral/compensation/controller/ReferralRewardCompensationController.java:L26 @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'PLATFORM_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/compensation/controller/ReferralRewardCompensationController.java:L37 @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'PLATFORM_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/compensation/controller/ReferralRewardCompensationController.java:L48 @PreAuthorize("hasRole('PLATFORM_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/compensation/controller/ReferralRewardCompensationController.java:L57 @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'RECRUITER', 'PLATFORM_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/compensation/controller/ReferralRewardCompensationController.java:L68 @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'RECRUITER', 'PLATFORM_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/compensation/controller/ReferralRewardCompensationController.java:L79 @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'PLATFORM_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/credits/controller/HirrCreditRedemptionRecoveryAndReconciliationController.java:L96 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'PLATFORM_ADMIN', 'FINANCE_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/credits/controller/HirrCreditRedemptionRecoveryAndReconciliationController.java:L176 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'PLATFORM_ADMIN', 'FINANCE_ADMIN')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
