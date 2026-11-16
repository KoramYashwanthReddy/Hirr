# REFERRAL_SYSTEM_READ permission evidence in referral

- src/main/java/com/hyrrapp/modules/referral/superadmin/analytics/controller/SuperAdminReferralAnalyticsController.java:L32 @PreAuthorize("hasRole('SUPER_ADMIN') or hasAuthority('REFERRAL_ANALYTICS_READ') or hasAuthority('REFERRAL_SYSTEM_READ')")
- src/main/java/com/hyrrapp/modules/referral/superadmin/audit/controller/SuperAdminReferralAuditExplorerController.java:L37 @PreAuthorize("hasRole('SUPER_ADMIN') or hasAuthority('REFERRAL_AUDIT_EXPLORER') or hasAuthority('REFERRAL_SYSTEM_READ')")
- src/main/java/com/hyrrapp/modules/referral/superadmin/controller/SuperAdminReferralCommandCenterController.java:L25 @PreAuthorize("hasRole('SUPER_ADMIN') or hasAuthority('REFERRAL_SYSTEM_READ')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
