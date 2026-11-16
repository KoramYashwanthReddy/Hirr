# resumeintelligence data evidence

Entity-named files:

- src/main/java/com/hyrrapp/modules/resumeintelligence/contact/entity/ResumeContactExtractionEntity.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/entity/CandidateReconciliationAuditEntity.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/entity/DuplicateDetectionCaseEntity.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/enrichment/entity/ProfileEnrichmentAuditEventEntity.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/enrichment/entity/ProfileEnrichmentConflictEntity.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/enrichment/entity/ProfileEnrichmentFieldChangeEntity.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/enrichment/entity/ProfileEnrichmentOperationEntity.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/experience/entity/ResumeExperienceExtractionEntity.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/layout/entity/ResumeLayoutAdaptationEntity.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/orchestration/entity/ResumeProcessingAttemptEntity.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/orchestration/entity/ResumeProcessingJobEntity.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/orchestration/entity/ResumeProcessingStageEntity.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/provenance/entity/ResumeExtractionProvenanceEntity.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/qualifications/entity/ResumeQualificationExtractionEntity.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/quality/entity/ResumeQualityAssessmentEntity.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/quota/entity/ResumeParsingQuotaAuditEventEntity.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/quota/entity/ResumeParsingQuotaLedgerEntity.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/quota/entity/ResumeParsingUsageOperationEntity.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/review/entity/ResumeExtractionStagingEntity.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/review/entity/ResumeReviewAuditEventEntity.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/section/entity/ResumeSectionRecognitionEntity.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/skills/entity/ResumeSkillCanonicalizationEntity.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/skills/entity/SkillReviewItemEntity.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/timeline/entity/ResumeEmploymentTimelineEntity.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/versioning/entity/ResumeExtractionResultEntity.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/versioning/entity/ResumeParsingResultEntity.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/versioning/entity/ResumeVersionAuditEntity.java

DTO-named files:

- src/main/java/com/hyrrapp/modules/resumeintelligence/alignment/dto/AlignmentGapSummaryDto.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/alignment/dto/CertificationAlignmentDto.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/alignment/dto/EducationAlignmentDto.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/alignment/dto/EligibleJobSummaryDto.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/alignment/dto/ExperienceAlignmentDto.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/alignment/dto/ImprovementGuidanceDto.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/alignment/dto/ResumeJobAlignmentRequest.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/alignment/dto/ResumeJobAlignmentResultDto.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/alignment/dto/SkillAlignmentDto.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/candidate/dto/CandidateResumeIntelligenceDashboardDto.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/candidate/dto/ResumeIntelligenceDetailDto.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/candidate/dto/ResumeIntelligenceSummaryItemDto.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/comparison/dto/CertificationChangeDto.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/comparison/dto/ComparisonSummaryDto.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/comparison/dto/DocumentDiagnosticsComparisonDto.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/comparison/dto/EducationChangeDto.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/comparison/dto/EmploymentChangeDto.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/comparison/dto/FieldChangeDto.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/comparison/dto/LanguageChangeDto.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/comparison/dto/ProjectChangeDto.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/comparison/dto/QualityAssessmentComparisonDto.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/comparison/dto/ResumeVersionComparisonRequest.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/comparison/dto/ResumeVersionComparisonResultDto.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/comparison/dto/SkillChangeDto.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/contact/dto/ExtractedContactFieldDto.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/contact/dto/ExtractedContactProfileDto.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/contract/ResumeProcessingRequest.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/dto/ArchitectureDiagnosticDto.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/dto/ComponentInventoryItemDto.java
- src/main/java/com/hyrrapp/modules/resumeintelligence/dto/IntegrationRiskDto.java

Fields and relationships require source/schema review.
