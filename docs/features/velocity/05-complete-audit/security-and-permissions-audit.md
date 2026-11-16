# velocity security audit

- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L63 RECRUITER @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L63 ADMIN @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L63 SUPER_ADMIN @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L83 RECRUITER @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L83 ADMIN @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L83 SUPER_ADMIN @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L92 ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L92 SUPER_ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L102 ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L102 SUPER_ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L113 ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L113 SUPER_ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L128 RECRUITER @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L128 ADMIN @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L128 SUPER_ADMIN @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L137 ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L137 SUPER_ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L163 RECRUITER @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L163 ADMIN @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L163 SUPER_ADMIN @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L185 ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L185 SUPER_ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")

No unmapped literal found in scanned annotations.

Verify global security, tenant/resource ownership and denied behavior.
