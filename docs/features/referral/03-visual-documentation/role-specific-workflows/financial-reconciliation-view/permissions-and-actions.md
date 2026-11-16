# FINANCIAL_RECONCILIATION_VIEW permission evidence in referral

- src/main/java/com/hyrrapp/modules/referral/superadmin/financial/controller/SuperAdminReferralFinancialController.java:L32 @PreAuthorize("hasRole('SUPER_ADMIN') or hasAuthority('FINANCIAL_RECONCILIATION_VIEW') or hasAuthority('FINANCIAL_AUDIT_MANAGE') or hasAuthority('REFERRAL_FINANCIAL_MANAGE')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
