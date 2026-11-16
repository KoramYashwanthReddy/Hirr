# FINANCE_ADMIN permission evidence in referral

- src/main/java/com/hyrrapp/modules/referral/budget/controller/ReferralFinancialConcurrencyController.java:L22 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'FINANCE_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/credits/controller/HirrCreditRedemptionRecoveryAndReconciliationController.java:L96 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'PLATFORM_ADMIN', 'FINANCE_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/credits/controller/HirrCreditRedemptionRecoveryAndReconciliationController.java:L176 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'PLATFORM_ADMIN', 'FINANCE_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/escrow/controller/ReferralRewardEscrowController.java:L29 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'FINANCE_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/escrow/controller/ReferralRewardEscrowController.java:L41 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'FINANCE_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/escrow/controller/ReferralRewardEscrowController.java:L52 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'FINANCE_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/escrow/controller/ReferralRewardEscrowController.java:L63 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'FINANCE_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/escrow/controller/ReferralRewardEscrowController.java:L78 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'FINANCE_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/escrow/controller/ReferralRewardEscrowController.java:L89 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'FINANCE_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/escrow/controller/ReferralRewardEscrowController.java:L100 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'FINANCE_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/escrow/controller/ReferralRewardEscrowController.java:L115 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'FINANCE_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/maturation/controller/ReferralRewardMaturationController.java:L39 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'FINANCE_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/maturation/controller/ReferralRewardMaturationController.java:L49 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'FINANCE_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/maturation/controller/ReferralRewardMaturationController.java:L60 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'FINANCE_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/maturation/controller/ReferralRewardMaturationController.java:L73 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'FINANCE_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/maturation/controller/ReferralRewardMaturationController.java:L85 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'FINANCE_ADMIN')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
