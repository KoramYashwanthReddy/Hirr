# FINANCIAL_RECONCILIATION_VIEW — referral

Status IMPLEMENTED_UNVERIFIED. Absent from global Role enum; mapping UNKNOWN.

Evidence:

- src/main/java/com/hyrrapp/modules/referral/superadmin/financial/controller/SuperAdminReferralFinancialController.java:L32 @PreAuthorize("hasRole('SUPER_ADMIN') or hasAuthority('FINANCIAL_RECONCILIATION_VIEW') or hasAuthority('FINANCIAL_AUDIT_MANAGE') or hasAuthority('REFERRAL_FINANCIAL_MANAGE')")
