# REFERRAL_FRAUD_INVESTIGATE permission evidence in referral

- src/main/java/com/hyrrapp/modules/referral/superadmin/fraud/controller/SuperAdminReferralFraudInvestigationController.java:L33 @PreAuthorize("hasRole('SUPER_ADMIN') or hasAuthority('REFERRAL_FRAUD_INVESTIGATE')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
