# RECRUITER permission evidence in support

- src/main/java/com/hyrrapp/modules/support/identityresolution/controller/CrossChannelIdentityResolutionController.java:L76 @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN', 'USER', 'CANDIDATE', 'RECRUITER')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
