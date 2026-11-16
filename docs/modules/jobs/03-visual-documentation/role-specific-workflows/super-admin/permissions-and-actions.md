# SUPER_ADMIN permission evidence in jobs

- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/AdminModerationController.java:L31 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminJobController.java:L31 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminPosterVerificationController.java:L25 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/controller/SuperAdminJobController.java:L35 @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/form/controller/DynamicJobFormController.java:L24 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/jobs/migration/controller/TrustedJobSearchMigrationAdminController.java:L26 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/migration/controller/TrustedJobSearchMigrationAdminController.java:L32 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/migration/controller/TrustedJobSearchMigrationAdminController.java:L39 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/postlaunch/controller/CandidateExperienceFeedbackController.java:L52 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/postlaunch/controller/CandidateExperienceFeedbackController.java:L63 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/postlaunch/controller/ContinuousImprovementProposalController.java:L27 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/postlaunch/controller/TrustedJobSearchDefectController.java:L27 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/postlaunch/controller/TrustedJobSearchMetricsController.java:L29 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/postlaunch/controller/TrustedJobSearchMetricsController.java:L37 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/responsiveness/controller/RecruiterResponsivenessController.java:L23 @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/syndication/controller/JobSyndicationController.java:L39 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/jobs/syndication/controller/JobSyndicationController.java:L49 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/jobs/syndication/controller/JobSyndicationController.java:L60 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/jobs/syndication/controller/JobSyndicationController.java:L71 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/jobs/taxonomy/controller/AdminTaxonomyController.java:L17 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
