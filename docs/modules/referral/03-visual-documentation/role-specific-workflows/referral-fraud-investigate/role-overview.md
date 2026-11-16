# REFERRAL_FRAUD_INVESTIGATE — referral

Status IMPLEMENTED_UNVERIFIED. Absent from global Role enum; mapping UNKNOWN.

Evidence:

- src/main/java/com/hyrrapp/modules/referral/superadmin/fraud/controller/SuperAdminReferralFraudInvestigationController.java:L33 @PreAuthorize("hasRole('SUPER_ADMIN') or hasAuthority('REFERRAL_FRAUD_INVESTIGATE')")
