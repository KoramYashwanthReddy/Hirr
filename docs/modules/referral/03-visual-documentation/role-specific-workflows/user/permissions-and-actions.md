# USER permission evidence in referral

- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralCandidateConsentController.java:L30 @PreAuthorize("hasAnyRole('USER', 'CANDIDATE', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralCandidateConsentController.java:L43 @PreAuthorize("hasAnyRole('USER', 'CANDIDATE', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralCandidateConsentController.java:L57 @PreAuthorize("hasAnyRole('USER', 'CANDIDATE', 'RECRUITER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralCandidateConsentController.java:L67 @PreAuthorize("hasAnyRole('USER', 'CANDIDATE', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralCandidateConsentController.java:L77 @PreAuthorize("hasAnyRole('USER', 'CANDIDATE', 'RECRUITER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralCandidateConsentController.java:L87 @PreAuthorize("hasAnyRole('USER', 'CANDIDATE', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralCandidateConsentController.java:L100 @PreAuthorize("hasAnyRole('USER', 'CANDIDATE', 'RECRUITER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralVerificationEvidenceController.java:L30 @PreAuthorize("hasAnyRole('USER', 'CANDIDATE', 'RECRUITER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralVerificationEvidenceController.java:L53 @PreAuthorize("hasAnyRole('USER', 'CANDIDATE', 'RECRUITER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralVerificationEvidenceController.java:L67 @PreAuthorize("hasAnyRole('USER', 'CANDIDATE', 'RECRUITER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralVerificationEvidenceController.java:L77 @PreAuthorize("hasAnyRole('USER', 'CANDIDATE', 'RECRUITER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/referral/credits/controller/HirrCreditWalletController.java:L108 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'USER')")
- src/main/java/com/hyrrapp/modules/referral/outcome/controller/ReferralRecruitmentOutcomeController.java:L41 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER', 'COMPANY_ADMIN', 'CANDIDATE', 'USER')")
- src/main/java/com/hyrrapp/modules/referral/outcome/controller/ReferralRecruitmentOutcomeController.java:L53 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER', 'COMPANY_ADMIN', 'CANDIDATE', 'USER')")
- src/main/java/com/hyrrapp/modules/referral/outcome/controller/ReferralRecruitmentOutcomeController.java:L113 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER', 'COMPANY_ADMIN', 'CANDIDATE', 'USER')")
- src/main/java/com/hyrrapp/modules/referral/outcome/controller/ReferralRecruitmentOutcomeController.java:L123 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER', 'COMPANY_ADMIN', 'USER')")
- src/main/java/com/hyrrapp/modules/referral/outcome/controller/ReferralRecruitmentOutcomeController.java:L133 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER', 'COMPANY_ADMIN', 'USER')")
- src/main/java/com/hyrrapp/modules/referral/tax/controller/ReferralTaxComplianceController.java:L169 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'USER', 'CANDIDATE')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
