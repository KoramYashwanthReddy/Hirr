# REFERRAL_AUDIT_EXPLORER — referral

Status IMPLEMENTED_UNVERIFIED. Absent from global Role enum; mapping UNKNOWN.

Evidence:

- src/main/java/com/hyrrapp/modules/referral/superadmin/audit/controller/SuperAdminReferralAuditExplorerController.java:L37 @PreAuthorize("hasRole('SUPER_ADMIN') or hasAuthority('REFERRAL_AUDIT_EXPLORER') or hasAuthority('REFERRAL_SYSTEM_READ')")
