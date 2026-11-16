# REFERRAL_DISPUTE_INVESTIGATE — referral

Status IMPLEMENTED_UNVERIFIED. Absent from global Role enum; mapping UNKNOWN.

Evidence:

- src/main/java/com/hyrrapp/modules/referral/dispute/controller/SuperAdminReferralDisputeController.java:L35 @PreAuthorize("hasRole('SUPER_ADMIN') or hasAuthority('REFERRAL_DISPUTE_INVESTIGATE')")
