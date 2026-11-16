# REFERRAL_CREDIT_ADJUST permission evidence in referral

- src/main/java/com/hyrrapp/modules/referral/dispute/controller/SuperAdminReferralDisputeController.java:L214 @PreAuthorize("hasRole('SUPER_ADMIN') or hasAuthority('REFERRAL_CREDIT_ADJUST')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
