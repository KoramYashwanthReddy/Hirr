# recruitment backend source inventory

- src/main/java/com/hyrrapp/modules/recruitment/analytics/controller/RecruitmentAnalyticsController.java
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java
- src/main/java/com/hyrrapp/modules/recruitment/compensation/controller/SalaryComparisonController.java
- src/main/java/com/hyrrapp/modules/recruitment/consistency/controller/RecruitmentConsistencyOperationsController.java
- src/main/java/com/hyrrapp/modules/recruitment/controller/CandidateCommunicationController.java
- src/main/java/com/hyrrapp/modules/recruitment/controller/CandidateOfferController.java
- src/main/java/com/hyrrapp/modules/recruitment/controller/CandidatePreHireController.java
- src/main/java/com/hyrrapp/modules/recruitment/controller/HiringCollaborationController.java
- src/main/java/com/hyrrapp/modules/recruitment/controller/JobOfferController.java
- src/main/java/com/hyrrapp/modules/recruitment/controller/RecruiterCommunicationController.java
- src/main/java/com/hyrrapp/modules/recruitment/controller/RecruiterOfferDeliveryController.java
- src/main/java/com/hyrrapp/modules/recruitment/controller/RecruiterPreHireVerificationController.java
- src/main/java/com/hyrrapp/modules/recruitment/controller/RecruitmentConsumerOperationsController.java
- src/main/java/com/hyrrapp/modules/recruitment/controller/RecruitmentDocumentController.java
- src/main/java/com/hyrrapp/modules/recruitment/controller/RecruitmentTaskController.java
- src/main/java/com/hyrrapp/modules/recruitment/controller/RecruitmentWorkflowController.java
- src/main/java/com/hyrrapp/modules/recruitment/controller/ScreeningWorkflowController.java
- src/main/java/com/hyrrapp/modules/recruitment/fairhiring/controller/FairHiringController.java
- src/main/java/com/hyrrapp/modules/recruitment/governance/controller/RecruitmentAuditAndGovernanceController.java
- src/main/java/com/hyrrapp/modules/recruitment/jobs/controller/RecruitmentJobOperationsController.java
- src/main/java/com/hyrrapp/modules/recruitment/talentpool/controller/RecruiterTalentPoolController.java

Services:

- src/main/java/com/hyrrapp/modules/recruitment/analytics/service/RecruitmentAdvancedAnalyticsService.java
- src/main/java/com/hyrrapp/modules/recruitment/cache/RecruitmentCacheKeyService.java
- src/main/java/com/hyrrapp/modules/recruitment/cache/RecruitmentCacheService.java
- src/main/java/com/hyrrapp/modules/recruitment/calibration/service/HiringCalibrationService.java
- src/main/java/com/hyrrapp/modules/recruitment/compensation/service/SalaryComparisonService.java
- src/main/java/com/hyrrapp/modules/recruitment/consistency/service/RecruitmentDistributedConsistencyService.java
- src/main/java/com/hyrrapp/modules/recruitment/fairhiring/service/FairHiringService.java
- src/main/java/com/hyrrapp/modules/recruitment/governance/service/RecruitmentAuditLogService.java
- src/main/java/com/hyrrapp/modules/recruitment/governance/service/RecruitmentPrivacyAndRetentionService.java
- src/main/java/com/hyrrapp/modules/recruitment/notification/service/RecruitmentNotificationService.java
- src/main/java/com/hyrrapp/modules/recruitment/service/HiringCollaborationService.java
- src/main/java/com/hyrrapp/modules/recruitment/service/JobOfferService.java
- src/main/java/com/hyrrapp/modules/recruitment/service/OfferDeliveryAndNegotiationService.java
- src/main/java/com/hyrrapp/modules/recruitment/service/PreHireVerificationAndConfirmationService.java
- src/main/java/com/hyrrapp/modules/recruitment/service/RecruitmentCommunicationService.java
- src/main/java/com/hyrrapp/modules/recruitment/service/RecruitmentDocumentService.java
- src/main/java/com/hyrrapp/modules/recruitment/service/RecruitmentTaskService.java
- src/main/java/com/hyrrapp/modules/recruitment/service/RecruitmentWorkflowAutomationService.java
- src/main/java/com/hyrrapp/modules/recruitment/service/ScreeningWorkflowService.java
- src/main/java/com/hyrrapp/modules/recruitment/talentpool/service/RecruiterTalentPoolService.java

Repositories:

- src/main/java/com/hyrrapp/modules/recruitment/analytics/repository/RecruitmentAnalyticsDailyMetricRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/calibration/repository/CalibrationActionItemRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/calibration/repository/CalibrationConsensusHistoryRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/calibration/repository/CalibrationDiscussionCommentRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/calibration/repository/CalibrationDiscussionTopicRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/calibration/repository/HiringCalibrationWorkspaceRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/compensation/repository/CandidateSavedComparisonRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/consistency/repository/RecruitmentReconciliationLogRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/fairhiring/repository/FairHiringAuditLogRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/fairhiring/repository/FairHiringConfigurationRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/fairhiring/repository/FairHiringRevealEventRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/governance/repository/RecruitmentAuditLogRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/governance/repository/RecruitmentLegalHoldRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/governance/repository/RecruitmentPrivacyRequestRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/governance/repository/RecruitmentRetentionPolicyRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/notification/repository/RecruitmentNotificationDeliveryRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/repository/ApplicationDocumentRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/repository/ApplicationScreeningAssessmentRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/repository/ApplicationScreeningItemAssessmentRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/repository/FinalHiringConfirmationRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/repository/HiringDecisionActionRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/repository/HiringDecisionRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/repository/JobOfferActionRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/repository/JobOfferRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/repository/JobScreeningCriteriaRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/repository/JobScreeningCriterionItemRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/repository/OfferDeliveryAttemptRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/repository/OfferNegotiationRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/repository/PreHireEvidenceSubmissionRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/repository/PreHireRequirementTemplateRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/repository/PreHireVerificationCaseRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/repository/PreHireWorkflowRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/repository/RecruitmentCommunicationDeliveryAttemptRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/repository/RecruitmentCommunicationRepository.java
- src/main/java/com/hyrrapp/modules/recruitment/repository/RecruitmentCommunicationTemplateRepository.java

Entity=0, DTO=134. Behavior is not inferred from names.
