# jobs business rule evidence

Role source lines:

- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/AdminModerationController.java:L31 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/AdminModerationController.java:L31 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminJobController.java:L31 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminJobController.java:L31 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminPosterVerificationController.java:L25 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminPosterVerificationController.java:L25 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobStarController.java:L30 @PreAuthorize("hasRole('USER')")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobStarController.java:L40 @PreAuthorize("hasRole('USER')")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobStarController.java:L60 @PreAuthorize("hasRole('USER')")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobStarController.java:L73 @PreAuthorize("hasRole('USER')")
- src/main/java/com/hyrrapp/modules/jobs/controller/SuperAdminJobController.java:L35 @PreAuthorize("hasRole('SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/form/controller/DynamicJobFormController.java:L24 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/jobs/form/controller/DynamicJobFormController.java:L24 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/jobs/form/controller/DynamicJobFormController.java:L24 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/jobs/form/controller/DynamicJobFormController.java:L24 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/jobs/form/controller/DynamicJobFormController.java:L24 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/jobs/migration/controller/TrustedJobSearchMigrationAdminController.java:L26 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/migration/controller/TrustedJobSearchMigrationAdminController.java:L26 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/migration/controller/TrustedJobSearchMigrationAdminController.java:L32 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/migration/controller/TrustedJobSearchMigrationAdminController.java:L32 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/migration/controller/TrustedJobSearchMigrationAdminController.java:L39 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/migration/controller/TrustedJobSearchMigrationAdminController.java:L39 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/postlaunch/controller/CandidateExperienceFeedbackController.java:L52 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/postlaunch/controller/CandidateExperienceFeedbackController.java:L52 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/postlaunch/controller/CandidateExperienceFeedbackController.java:L63 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/postlaunch/controller/CandidateExperienceFeedbackController.java:L63 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/postlaunch/controller/ContinuousImprovementProposalController.java:L27 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/postlaunch/controller/ContinuousImprovementProposalController.java:L27 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/postlaunch/controller/TrustedJobSearchDefectController.java:L27 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/postlaunch/controller/TrustedJobSearchDefectController.java:L27 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/postlaunch/controller/TrustedJobSearchMetricsController.java:L29 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/postlaunch/controller/TrustedJobSearchMetricsController.java:L29 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/postlaunch/controller/TrustedJobSearchMetricsController.java:L37 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/postlaunch/controller/TrustedJobSearchMetricsController.java:L37 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/jobs/responsiveness/controller/RecruiterResponsivenessController.java:L23 @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")

Enum/status types:

- src/main/java/com/hyrrapp/modules/jobs/authenticity/enums/EmployerVerificationStatus.java
- src/main/java/com/hyrrapp/modules/jobs/authenticity/enums/JobFraudReportStatus.java
- src/main/java/com/hyrrapp/modules/jobs/authenticity/enums/JobModerationActionType.java
- src/main/java/com/hyrrapp/modules/jobs/authenticity/enums/JobRiskAssessmentStatus.java
- src/main/java/com/hyrrapp/modules/jobs/bulk/enums/BulkJobBatchStatus.java
- src/main/java/com/hyrrapp/modules/jobs/bulk/enums/BulkJobOperationType.java
- src/main/java/com/hyrrapp/modules/jobs/bulk/enums/BulkRowStatus.java
- src/main/java/com/hyrrapp/modules/jobs/compensation/SalaryDisclosureStatus.java
- src/main/java/com/hyrrapp/modules/jobs/enums/JobPostingStatus.java
- src/main/java/com/hyrrapp/modules/jobs/enums/JobPromotionStatus.java
- src/main/java/com/hyrrapp/modules/jobs/enums/JobStatus.java
- src/main/java/com/hyrrapp/modules/jobs/enums/JobType.java
- src/main/java/com/hyrrapp/modules/jobs/enums/PosterVerificationStatus.java
- src/main/java/com/hyrrapp/modules/jobs/form/enums/JobFormFieldType.java
- src/main/java/com/hyrrapp/modules/jobs/form/enums/JobFormVersionStatus.java
- src/main/java/com/hyrrapp/modules/jobs/information/InformationState.java
- src/main/java/com/hyrrapp/modules/jobs/postlaunch/enums/DefectStatus.java
- src/main/java/com/hyrrapp/modules/jobs/postlaunch/enums/FeedbackReviewStatus.java
- src/main/java/com/hyrrapp/modules/jobs/postlaunch/enums/ProposalStatus.java
- src/main/java/com/hyrrapp/modules/jobs/quality/JobCompletenessStatus.java
- src/main/java/com/hyrrapp/modules/jobs/quality/JobFreshnessStatus.java
- src/main/java/com/hyrrapp/modules/jobs/requirements/RequirementCompletenessStatus.java
- src/main/java/com/hyrrapp/modules/jobs/responsiveness/classification/MeaningfulResponseEventType.java
- src/main/java/com/hyrrapp/modules/jobs/responsiveness/enums/CommitmentLifecycleStatus.java
- src/main/java/com/hyrrapp/modules/jobs/taxonomy/enums/LocationType.java

Transitions require method-level verification.
