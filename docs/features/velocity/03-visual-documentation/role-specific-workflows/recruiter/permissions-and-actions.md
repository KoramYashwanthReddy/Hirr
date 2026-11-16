# RECRUITER permission evidence in velocity

- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L63 @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L83 @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L128 @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java:L163 @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
