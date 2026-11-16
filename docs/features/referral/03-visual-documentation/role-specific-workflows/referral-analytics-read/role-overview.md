# REFERRAL_ANALYTICS_READ — referral

Status IMPLEMENTED_UNVERIFIED. Absent from global Role enum; mapping UNKNOWN.

Evidence:

- src/main/java/com/hyrrapp/modules/referral/superadmin/analytics/controller/SuperAdminReferralAnalyticsController.java:L32 @PreAuthorize("hasRole('SUPER_ADMIN') or hasAuthority('REFERRAL_ANALYTICS_READ') or hasAuthority('REFERRAL_SYSTEM_READ')")
