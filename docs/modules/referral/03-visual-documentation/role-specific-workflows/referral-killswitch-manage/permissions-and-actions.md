# REFERRAL_KILLSWITCH_MANAGE permission evidence in referral

- src/main/java/com/hyrrapp/modules/referral/superadmin/killswitch/controller/SuperAdminReferralEmergencyControlController.java:L29 @PreAuthorize("hasRole('SUPER_ADMIN') or hasAuthority('REFERRAL_KILLSWITCH_MANAGE') or hasAuthority('REFERRAL_EMERGENCY_MANAGE')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
