# REFERRAL_DISPUTE_INVESTIGATE permission evidence in referral

- src/main/java/com/hyrrapp/modules/referral/dispute/controller/SuperAdminReferralDisputeController.java:L35 @PreAuthorize("hasRole('SUPER_ADMIN') or hasAuthority('REFERRAL_DISPUTE_INVESTIGATE')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
