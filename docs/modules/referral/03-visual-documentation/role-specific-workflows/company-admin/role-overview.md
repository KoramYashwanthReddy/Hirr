# COMPANY_ADMIN — referral

Status IMPLEMENTED_UNVERIFIED. Present in global Role enum.

Evidence:

- src/main/java/com/hyrrapp/modules/referral/budget/controller/BudgetConsumptionAndLimitController.java:L25 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/BudgetConsumptionAndLimitController.java:L35 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/BudgetConsumptionAndLimitController.java:L46 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/BudgetConsumptionAndLimitController.java:L57 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/BudgetConsumptionAndLimitController.java:L69 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/BudgetConsumptionAndLimitController.java:L80 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/BudgetConsumptionAndLimitController.java:L92 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/BudgetConsumptionAndLimitController.java:L102 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/BudgetConsumptionAndLimitController.java:L113 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/CampaignBudgetReservationController.java:L26 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/CampaignBudgetReservationController.java:L38 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/CampaignBudgetReservationController.java:L50 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/CampaignBudgetReservationController.java:L62 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/CampaignBudgetReservationController.java:L74 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/CampaignBudgetReservationController.java:L86 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/CampaignBudgetReservationController.java:L99 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/CampaignBudgetReservationController.java:L112 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/CampaignBudgetReservationController.java:L124 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/CampaignBudgetReservationController.java:L137 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/ReferralFinancialConcurrencyController.java:L22 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'FINANCE_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/compensation/controller/ReferralRewardCompensationController.java:L26 @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'PLATFORM_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/compensation/controller/ReferralRewardCompensationController.java:L37 @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'PLATFORM_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/compensation/controller/ReferralRewardCompensationController.java:L57 @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'RECRUITER', 'PLATFORM_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/compensation/controller/ReferralRewardCompensationController.java:L68 @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'RECRUITER', 'PLATFORM_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/compensation/controller/ReferralRewardCompensationController.java:L79 @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'PLATFORM_ADMIN')")
