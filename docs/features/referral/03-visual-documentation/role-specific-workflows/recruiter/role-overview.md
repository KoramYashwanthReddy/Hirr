# RECRUITER — referral

Status IMPLEMENTED_UNVERIFIED. Present in global Role enum.

Evidence:

- src/main/java/com/hyrrapp/modules/referral/budget/controller/CampaignBudgetReservationController.java:L26 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/CampaignBudgetReservationController.java:L62 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/CampaignBudgetReservationController.java:L112 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/CampaignBudgetReservationController.java:L124 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/ReferralFinancialConcurrencyController.java:L22 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'FINANCE_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/compensation/controller/ReferralRewardCompensationController.java:L57 @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'RECRUITER', 'PLATFORM_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/compensation/controller/ReferralRewardCompensationController.java:L68 @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'RECRUITER', 'PLATFORM_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralCandidateConsentController.java:L57 @PreAuthorize("hasAnyRole('USER', 'CANDIDATE', 'RECRUITER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralCandidateConsentController.java:L77 @PreAuthorize("hasAnyRole('USER', 'CANDIDATE', 'RECRUITER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralCandidateConsentController.java:L100 @PreAuthorize("hasAnyRole('USER', 'CANDIDATE', 'RECRUITER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralVerificationEvidenceAdminController.java:L32 @PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralVerificationEvidenceAdminController.java:L44 @PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralVerificationEvidenceController.java:L30 @PreAuthorize("hasAnyRole('USER', 'CANDIDATE', 'RECRUITER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralVerificationEvidenceController.java:L41 @PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralVerificationEvidenceController.java:L53 @PreAuthorize("hasAnyRole('USER', 'CANDIDATE', 'RECRUITER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralVerificationEvidenceController.java:L67 @PreAuthorize("hasAnyRole('USER', 'CANDIDATE', 'RECRUITER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralVerificationEvidenceController.java:L77 @PreAuthorize("hasAnyRole('USER', 'CANDIDATE', 'RECRUITER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralDomainController.java:L26 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralRiskAssessmentController.java:L36 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralRiskAssessmentController.java:L53 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralRiskAssessmentController.java:L68 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralRiskAssessmentController.java:L84 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralRiskAssessmentController.java:L103 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/referral/credits/controller/HirrCreditsDomainController.java:L64 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/referral/credits/controller/HirrCreditsDomainController.java:L99 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
