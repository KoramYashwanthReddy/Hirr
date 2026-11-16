# REFERRAL_SYSTEM_MANAGE permission evidence in referral

- src/main/java/com/hyrrapp/modules/referral/notification/controller/SuperAdminReferralNotificationController.java:L31 @PreAuthorize("hasRole('SUPER_ADMIN') or hasAuthority('REFERRAL_SYSTEM_MANAGE')")
- src/main/java/com/hyrrapp/modules/referral/privacy/controller/SuperAdminReferralPrivacyController.java:L30 @PreAuthorize("hasRole('SUPER_ADMIN') or hasAuthority('REFERRAL_SYSTEM_MANAGE')")
- src/main/java/com/hyrrapp/modules/referral/superadmin/outbox/controller/SuperAdminReferralOutboxController.java:L29 @PreAuthorize("hasRole('SUPER_ADMIN') or hasAuthority('REFERRAL_SYSTEM_MANAGE')")
- src/main/java/com/hyrrapp/modules/referral/superadmin/workers/controller/SuperAdminWorkerCoordinationController.java:L31 @PreAuthorize("hasRole('SUPER_ADMIN') or hasAuthority('REFERRAL_SYSTEM_MANAGE')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
