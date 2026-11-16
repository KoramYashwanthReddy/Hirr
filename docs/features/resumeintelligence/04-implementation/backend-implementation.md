# resumeintelligence backend source inventory

- src/main/java/com/hyrrapp/modules/resumeintelligence/alignment/controller/ResumeJobAlignmentController.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/candidate/controller/CandidateResumeIntelligenceController.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/comparison/controller/ResumeVersionComparisonController.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/controller/ResumeIntelligenceAdminController.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/controller/ResumeDuplicateDetectionController.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/enrichment/controller/CandidateProfileEnrichmentController.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/monitoring/controller/ResumeProcessingMonitoringController.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/quota/controller/ResumeParsingQuotaController.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/review/controller/ResumeReviewController.java

Services:

- src/main/java/com/hyrrapp/modules/resumeintelligence/alignment/service/ResumeJobAlignmentService.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/candidate/service/CandidateResumeIntelligenceService.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/comparison/service/ResumeVersionComparisonService.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/contact/service/ResumeContactExtractionService.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/service/CandidateRecordReconciliationService.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/service/ResumeDuplicateDetectionService.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/service/ResumeFingerprintService.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/enrichment/service/CandidateProfileEnrichmentService.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/experience/service/ResumeExperienceExtractionService.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/extraction/service/DocumentTextExtractionService.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/layout/service/ResumeFormatCompatibilityService.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/monitoring/service/ResumeProcessingMonitoringService.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/orchestration/service/ResumeProcessingJobService.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/orchestration/service/ResumeProcessingQueueService.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/provenance/service/ResumeExtractionProvenanceService.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/qualifications/service/ResumeQualificationsExtractionService.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/quality/service/ResumeQualityAssessmentService.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/quota/service/ResumeParsingQuotaService.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/review/service/ResumeExtractionStagingService.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/section/service/ResumeSectionRecognitionService.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/service/ResumeIntelligenceReadinessService.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/skills/service/ResumeSkillCanonicalizationService.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/skills/service/TaxonomyAdministrationService.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/timeline/service/ResumeEmploymentTimelineService.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/versioning/service/ResumeVersionService.java

Repositories:

- src/main/java/com/hyrrapp/modules/resumeintelligence/contact/repository/ResumeContactExtractionRepository.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/repository/CandidateReconciliationAuditRepository.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/repository/DuplicateDetectionCaseRepository.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/enrichment/repository/ProfileEnrichmentAuditEventRepository.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/enrichment/repository/ProfileEnrichmentConflictRepository.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/enrichment/repository/ProfileEnrichmentFieldChangeRepository.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/enrichment/repository/ProfileEnrichmentOperationRepository.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/experience/repository/ResumeExperienceExtractionRepository.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/layout/repository/ResumeLayoutAdaptationRepository.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/orchestration/repository/ResumeProcessingAttemptRepository.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/orchestration/repository/ResumeProcessingJobRepository.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/orchestration/repository/ResumeProcessingStageRepository.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/provenance/repository/ResumeExtractionProvenanceRepository.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/qualifications/repository/ResumeQualificationExtractionRepository.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/quality/repository/ResumeQualityAssessmentRepository.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/quota/repository/ResumeParsingQuotaAuditEventRepository.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/quota/repository/ResumeParsingQuotaLedgerRepository.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/quota/repository/ResumeParsingUsageOperationRepository.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/review/repository/ResumeExtractionStagingRepository.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/review/repository/ResumeReviewAuditEventRepository.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/section/repository/ResumeSectionRecognitionRepository.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/skills/repository/ResumeSkillCanonicalizationRepository.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/skills/repository/SkillReviewItemRepository.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/timeline/repository/ResumeEmploymentTimelineRepository.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/versioning/repository/ResumeExtractionResultRepository.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/versioning/repository/ResumeParsingResultRepository.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/versioning/repository/ResumeVersionAuditRepository.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/versioning/repository/ResumeVersionRepository.java

Entity=27, DTO=115. Behavior is not inferred from names.
