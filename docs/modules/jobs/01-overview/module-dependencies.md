# jobs dependency evidence

Controllers:

- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/AdminModerationController.java
- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/EmployerVerificationController.java
- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/JobFraudReportController.java
- src/main/java/com/hyrrapp/modules/jobs/bulk/controller/BulkJobController.java
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminJobController.java
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminPosterVerificationController.java
- src/main/java/com/hyrrapp/modules/jobs/controller/IndividualPosterController.java
- src/main/java/com/hyrrapp/modules/jobs/controller/JobCollectionController.java
- src/main/java/com/hyrrapp/modules/jobs/controller/JobFeedbackController.java
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java
- src/main/java/com/hyrrapp/modules/jobs/controller/JobPromotionController.java
- src/main/java/com/hyrrapp/modules/jobs/controller/JobStarController.java
- src/main/java/com/hyrrapp/modules/jobs/controller/SuperAdminJobController.java
- src/main/java/com/hyrrapp/modules/jobs/features/TrustedJobSearchFeatureCapabilitiesController.java
- src/main/java/com/hyrrapp/modules/jobs/form/controller/CandidateJobFormController.java
- src/main/java/com/hyrrapp/modules/jobs/form/controller/DynamicJobFormController.java
- src/main/java/com/hyrrapp/modules/jobs/migration/controller/TrustedJobSearchMigrationAdminController.java
- src/main/java/com/hyrrapp/modules/jobs/postlaunch/controller/CandidateExperienceFeedbackController.java
- src/main/java/com/hyrrapp/modules/jobs/postlaunch/controller/ContinuousImprovementProposalController.java
- src/main/java/com/hyrrapp/modules/jobs/postlaunch/controller/TrustedJobSearchDefectController.java
- src/main/java/com/hyrrapp/modules/jobs/postlaunch/controller/TrustedJobSearchMetricsController.java
- src/main/java/com/hyrrapp/modules/jobs/requirements/classification/JobRequirementsClassificationController.java
- src/main/java/com/hyrrapp/modules/jobs/responsiveness/controller/JobResponsivenessController.java
- src/main/java/com/hyrrapp/modules/jobs/responsiveness/controller/RecruiterResponsivenessController.java
- src/main/java/com/hyrrapp/modules/jobs/seo/controller/JobPublicViewController.java
- src/main/java/com/hyrrapp/modules/jobs/seo/controller/JobSeoController.java
- src/main/java/com/hyrrapp/modules/jobs/syndication/controller/JobSyndicationController.java
- src/main/java/com/hyrrapp/modules/jobs/taxonomy/controller/AdminTaxonomyController.java
- src/main/java/com/hyrrapp/modules/jobs/taxonomy/controller/ReferenceDataController.java

Services:

- src/main/java/com/hyrrapp/modules/jobs/authenticity/service/EmployerVerificationService.java
- src/main/java/com/hyrrapp/modules/jobs/authenticity/service/JobFraudReportingService.java
- src/main/java/com/hyrrapp/modules/jobs/authenticity/service/JobModerationService.java
- src/main/java/com/hyrrapp/modules/jobs/authenticity/service/JobRiskAssessmentService.java
- src/main/java/com/hyrrapp/modules/jobs/bulk/service/BulkJobService.java
- src/main/java/com/hyrrapp/modules/jobs/bulk/service/JobDuplicateDetectionService.java
- src/main/java/com/hyrrapp/modules/jobs/compensation/JobCompensationService.java
- src/main/java/com/hyrrapp/modules/jobs/form/service/DynamicJobFormService.java
- src/main/java/com/hyrrapp/modules/jobs/information/JobInformationHandlingService.java
- src/main/java/com/hyrrapp/modules/jobs/migration/service/TrustedJobSearchMigrationSafetyService.java
- src/main/java/com/hyrrapp/modules/jobs/observability/JobAuditRetentionService.java
- src/main/java/com/hyrrapp/modules/jobs/postlaunch/service/CandidateExperienceFeedbackService.java
- src/main/java/com/hyrrapp/modules/jobs/postlaunch/service/ContinuousImprovementGovernanceService.java
- src/main/java/com/hyrrapp/modules/jobs/postlaunch/service/ImprovementSignalService.java
- src/main/java/com/hyrrapp/modules/jobs/postlaunch/service/TrustedJobSearchDefectService.java
- src/main/java/com/hyrrapp/modules/jobs/postlaunch/service/TrustedJobSearchMetricsService.java
- src/main/java/com/hyrrapp/modules/jobs/quality/JobQualityEvaluationService.java
- src/main/java/com/hyrrapp/modules/jobs/requirements/JobRequirementsService.java
- src/main/java/com/hyrrapp/modules/jobs/requirements/classification/JobRequirementsClassificationService.java
- src/main/java/com/hyrrapp/modules/jobs/responsiveness/classification/MeaningfulResponseClassifierService.java
- src/main/java/com/hyrrapp/modules/jobs/responsiveness/service/JobResponsivenessSignalService.java
- src/main/java/com/hyrrapp/modules/jobs/responsiveness/service/RecruiterResponseCommitmentService.java
- src/main/java/com/hyrrapp/modules/jobs/security/JobAuthorizationService.java
- src/main/java/com/hyrrapp/modules/jobs/seo/service/JobSeoService.java
- src/main/java/com/hyrrapp/modules/jobs/seo/service/JobSlugService.java
- src/main/java/com/hyrrapp/modules/jobs/service/AdminJobService.java
- src/main/java/com/hyrrapp/modules/jobs/service/BackgroundJobSchedulerService.java
- src/main/java/com/hyrrapp/modules/jobs/service/IndividualPosterEligibilityService.java
- src/main/java/com/hyrrapp/modules/jobs/service/JobAuditService.java
- src/main/java/com/hyrrapp/modules/jobs/service/JobCollectionService.java
- src/main/java/com/hyrrapp/modules/jobs/service/JobDetailsService.java
- src/main/java/com/hyrrapp/modules/jobs/service/JobEntitlementService.java
- src/main/java/com/hyrrapp/modules/jobs/service/JobFeedbackService.java
- src/main/java/com/hyrrapp/modules/jobs/service/JobManagementService.java
- src/main/java/com/hyrrapp/modules/jobs/service/JobPromotionService.java

Runtime dependencies require configuration/call-path review.
