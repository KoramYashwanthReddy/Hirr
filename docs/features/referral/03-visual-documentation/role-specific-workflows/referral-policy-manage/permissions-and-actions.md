# REFERRAL_POLICY_MANAGE permission evidence in referral

- src/main/java/com/hyrrapp/modules/referral/superadmin/policy/controller/SuperAdminReferralPolicyController.java:L32 @PreAuthorize("hasRole('SUPER_ADMIN') or hasAuthority('REFERRAL_POLICY_MANAGE')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
