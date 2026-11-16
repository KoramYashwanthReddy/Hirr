# REFERRAL_KILLSWITCH_MANAGE — referral

Status IMPLEMENTED_UNVERIFIED. Absent from global Role enum; mapping UNKNOWN.

Evidence:

- src/main/java/com/hyrrapp/modules/referral/superadmin/killswitch/controller/SuperAdminReferralEmergencyControlController.java:L29 @PreAuthorize("hasRole('SUPER_ADMIN') or hasAuthority('REFERRAL_KILLSWITCH_MANAGE') or hasAuthority('REFERRAL_EMERGENCY_MANAGE')")
