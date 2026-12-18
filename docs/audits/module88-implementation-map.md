# Module 88 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/support-quality-service-catalog.json`
```json
{
  "module": {
    "id": 88,
    "code": "MODULE-88",
    "name": "Support Quality Service, Agent Scorecards & Resolution Accuracy Reviews",
    "phase": 18,
    "phaseName": "Customer Success & Quality Assurance",
    "status": "ACTIVE",
    "version": "1.0.0"
  },
  "capabilities": {
    "qualityEvaluationForms": {
      "enabled": true,
      "versioningSupported": true,
      "responseTypes": [
        "PASS_FAIL",
        "RATING",
        "YES_NO_NA",
        "POINTS",
        "TEXT_FEEDBACK"
      ],
      "categories": [
        "COMMUNICATION_QUALITY",
        "ACCURACY_OF_INFORMATION",
        "TROUBLESHOOTING_QUALITY",
        "POLICY_COMPLIANCE",
        "SECURITY_PRIVACY",
        "RESOLUTION_COMPLETENESS",
        "DOCUMENTATION_QUALITY",
        "PROFESSIONAL_CONDUCT"
      ],
      "immutablePublishedVersions": true
    },
    "reviewLifecycle": {
      "enabled": true,
      "lifecycleStates": [
        "DRAFT",
        "ASSIGNED",
        "IN_PROGRESS",
        "SUBMITTED",
        "UNDER_CALIBRATION",
        "DISPUTED",
        "APPROVED",
        "REJECTED",
        "CANCELLED"
      ],
      "separationOfDutiesEnforced": true,
      "draftPersistenceSupported": true,
      "canonicalTicketGrounding": true
    },
    "deterministicScoringEngine": {
      "enabled": true,
      "formula": "Normalized score = (earned weighted points / applicable weighted max points) * 100",
      "nonApplicableExcludedFromDenominator": true,
      "criticalFailureSupported": true,
      "roundingPrecisionDecimals": 2
    },
    "resolutionAccuracy": {
      "enabled": true,
      "outcomes": [
        "ACCURATE",
        "PARTIALLY_ACCURATE",
        "INACCURATE",
        "INCONCLUSIVE",
        "NOT_APPLICABLE"
      ],
      "evidenceBackedFindings": true,
      "reopenHistoryInspection": true
    },
    "reviewDisputes": {
      "enabled": true,
      "statuses": [
        "SUBMITTED",
        "UNDER_ADJUDICATION",
        "UPHELD",
        "OVERTURNED",
        "REVISED",
        "CANCELLED"
      ],
      "originalReviewProtected": true,
      "adjudicationWorkflowAudited": true
    },
    "reviewerCalibration": {
      "enabled": true,
      "agreementPercentageCalculation": true,
      "criterionDiscrepancyTracking": true,
      "sessionHistoryPreserved": true
    },
    "agentScorecards": {
      "enabled": true,
      "reportingPeriods": [
        "CURRENT_MONTH",
        "PREVIOUS_MONTH",
        "LAST_30_DAYS",
        "LAST_90_DAYS",
        "CUSTOM"
      ],
      "databaseBackedAggregation": true,
      "insufficientDataHandling": true,
      "distinctFromZeroScore": true
    },
    "securityAndAuditing": {
      "auditorZeroMutationGuard": true,
      "roleSupportAuditorReadOnly": true,
      "ticketAuthorizationEnforced": true,
      "auditEventsPersisted": true
    }
  },
  "roles": {
    "SUPER_ADMIN": [
      "VIEW",
      "MANAGE_FORMS",
      "ASSIGN_REVIEWS",
      "PERFORM_REVIEWS",
      "APPROVE_REVIEWS",
      "ADJUDICATE_DISPUTES",
      "MANAGE_CALIBRATION",
      "VIEW_ALL_SCORECARDS"
    ],
    "ADMIN": [
      "VIEW",
      "MANAGE_FORMS",
      "ASSIGN_REVIEWS",
      "PERFORM_REVIEWS",
      "APPROVE_REVIEWS",
      "ADJUDICATE_DISPUTES",
      "MANAGE_CALIBRATION",
      "VIEW_ALL_SCORECARDS"
    ],
    "SUPPORT_ADMIN": [
      "VIEW",
      "MANAGE_FORMS",
      "ASSIGN_REVIEWS",
      "PERFORM_REVIEWS",
      "APPROVE_REVIEWS",
      "ADJUDICATE_DISPUTES",
      "MANAGE_CALIBRATION",
      "VIEW_ALL_SCORECARDS"
    ],
    "SUPPORT_MANAGER": [
      "VIEW",
      "ASSIGN_REVIEWS",
      "PERFORM_REVIEWS",
      "APPROVE_REVIEWS",
      "ADJUDICATE_DISPUTES",
      "MANAGE_CALIBRATION",
      "VIEW_TEAM_SCORECARDS"
    ],
    "SUPPORT_TEAM_LEAD": [
      "VIEW",
      "ASSIGN_REVIEWS",
      "PERFORM_REVIEWS",
      "APPROVE_REVIEWS",
      "DISPUTE_REVIEWS",
      "VIEW_TEAM_SCORECARDS"
    ],
    "SUPPORT_QUALITY_AUDITOR": [
      "VIEW",
      "PERFORM_REVIEWS",
      "APPROVE_REVIEWS",
      "MANAGE_CALIBRATION",
      "VIEW_ALL_SCORECARDS"
    ],
    "SUPPORT_SPECIALIST": [
      "VIEW_ASSIGNED_REVIEWS",
      "PERFORM_REVIEWS",
      "DISPUTE_REVIEWS",
      "VIEW_OWN_SCORECARD"
    ],
    "SUPPORT_AGENT": [
      "VIEW_ASSIGNED_REVIEWS",
      "DISPUTE_REVIEWS",
      "VIEW_OWN_SCORECARD"
    ],
    "SUPPORT_AUDITOR": [
      "READ_ONLY_AUDIT_ALL",
      "ZERO_MUTATION"
    ]
  }
}
```

## Database Migrations
- `src/main/resources/db/manual/V295_2__support_quality_service_agent_scorecards_and_resolution_accuracy_reviews.sql` (tables: sq_forms, sq_form_versions, sq_criteria, sq_reviews, sq_criterion_responses, sq_review_disputes, sq_calibration_sessions, sq_calibration_participants, sq_calibration_comparisons, sq_audit_events)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
- `src/main/java/com/hyrrapp/modules/support/quality/controller/SupportQualityController.java`
  - Endpoints: /api/v1/support/quality/api/v1/support/quality, /api/v1/support/quality/dashboard, /api/v1/support/quality/forms, /api/v1/support/quality/forms/{id}, /api/v1/support/quality/forms/{id}/publish, /api/v1/support/quality/forms/{id}/retire, /api/v1/support/quality/forms/{id}/versions, /api/v1/support/quality/forms/{id}/versions/{versionNumber}, /api/v1/support/quality/reviews, /api/v1/support/quality/reviews/{id}, /api/v1/support/quality/reviews/ticket/{ticketReference}, /api/v1/support/quality/reviews/{id}/draft, /api/v1/support/quality/reviews/{id}/submit, /api/v1/support/quality/reviews/{id}/approve, /api/v1/support/quality/reviews/{id}/reject, /api/v1/support/quality/reviews/{id}/responses, /api/v1/support/quality/reviews/{id}/accuracy, /api/v1/support/quality/disputes, /api/v1/support/quality/disputes/{id}, /api/v1/support/quality/reviews/{id}/disputes, /api/v1/support/quality/disputes/{id}/adjudicate, /api/v1/support/quality/calibration, /api/v1/support/quality/calibration/{id}, /api/v1/support/quality/calibration/{id}/comparisons, /api/v1/support/quality/calibration/{id}/complete, /api/v1/support/quality/scorecards/agent/{agentId}
  - Methods: getDashboardMetrics, listForms, getForm, createForm, updateForm, publishForm, retireForm, getFormVersions, getFormVersion, searchReviews, getReview, getReviewsForTicket, assignReview, saveDraft, submitReview, approveReview, rejectReview, getCriterionResponses, recordAccuracy, searchDisputes, getDispute, getDisputesForReview, submitDispute, adjudicateDispute, listCalibrationSessions
- `src/main/java/com/hyrrapp/modules/support/quality/dto/AdjudicateDisputeRequest.java`
- `src/main/java/com/hyrrapp/modules/support/quality/dto/AgentScorecardDto.java`
- `src/main/java/com/hyrrapp/modules/support/quality/dto/ApproveQualityReviewRequest.java`
- `src/main/java/com/hyrrapp/modules/support/quality/dto/AssignQualityReviewRequest.java`
- `src/main/java/com/hyrrapp/modules/support/quality/dto/CreateCalibrationSessionRequest.java`
- `src/main/java/com/hyrrapp/modules/support/quality/dto/CreateCriterionRequest.java`
- `src/main/java/com/hyrrapp/modules/support/quality/dto/CreateQualityFormRequest.java`
- `src/main/java/com/hyrrapp/modules/support/quality/dto/CreateReviewDisputeRequest.java`
- `src/main/java/com/hyrrapp/modules/support/quality/dto/QualityAuditEventDto.java`
- `src/main/java/com/hyrrapp/modules/support/quality/dto/QualityCalibrationSessionDto.java`
- `src/main/java/com/hyrrapp/modules/support/quality/dto/QualityCriterionDto.java`
- `src/main/java/com/hyrrapp/modules/support/quality/dto/QualityCriterionResponseDto.java`
- `src/main/java/com/hyrrapp/modules/support/quality/dto/QualityDashboardMetricsDto.java`
- `src/main/java/com/hyrrapp/modules/support/quality/dto/QualityFormDto.java`
- `src/main/java/com/hyrrapp/modules/support/quality/dto/QualityFormVersionDto.java`
- `src/main/java/com/hyrrapp/modules/support/quality/dto/QualityReviewDisputeDto.java`
- `src/main/java/com/hyrrapp/modules/support/quality/dto/QualityReviewDto.java`
- `src/main/java/com/hyrrapp/modules/support/quality/dto/RecordCalibrationComparisonRequest.java`
- `src/main/java/com/hyrrapp/modules/support/quality/dto/RecordResolutionAccuracyRequest.java`
- `src/main/java/com/hyrrapp/modules/support/quality/dto/RejectQualityReviewRequest.java`
- `src/main/java/com/hyrrapp/modules/support/quality/dto/SaveReviewDraftRequest.java`
- `src/main/java/com/hyrrapp/modules/support/quality/dto/SubmitQualityReviewRequest.java`
- `src/main/java/com/hyrrapp/modules/support/quality/dto/UpdateQualityFormRequest.java`
- `src/main/java/com/hyrrapp/modules/support/quality/entity/QualityAuditEventEntity.java`
- `src/main/java/com/hyrrapp/modules/support/quality/entity/QualityCalibrationComparisonEntity.java`
- `src/main/java/com/hyrrapp/modules/support/quality/entity/QualityCalibrationParticipantEntity.java`
- `src/main/java/com/hyrrapp/modules/support/quality/entity/QualityCalibrationSessionEntity.java`
- `src/main/java/com/hyrrapp/modules/support/quality/entity/QualityCriterionEntity.java`
- `src/main/java/com/hyrrapp/modules/support/quality/entity/QualityCriterionResponseEntity.java`
- `src/main/java/com/hyrrapp/modules/support/quality/entity/QualityFormEntity.java`
- `src/main/java/com/hyrrapp/modules/support/quality/entity/QualityFormVersionEntity.java`
- `src/main/java/com/hyrrapp/modules/support/quality/entity/QualityReviewDisputeEntity.java`
- `src/main/java/com/hyrrapp/modules/support/quality/entity/QualityReviewEntity.java`
- `src/main/java/com/hyrrapp/modules/support/quality/repository/QualityAuditEventRepository.java`
- `src/main/java/com/hyrrapp/modules/support/quality/repository/QualityCalibrationComparisonRepository.java`
- `src/main/java/com/hyrrapp/modules/support/quality/repository/QualityCalibrationParticipantRepository.java`
- `src/main/java/com/hyrrapp/modules/support/quality/repository/QualityCalibrationSessionRepository.java`
- `src/main/java/com/hyrrapp/modules/support/quality/repository/QualityCriterionRepository.java`
- `src/main/java/com/hyrrapp/modules/support/quality/repository/QualityCriterionResponseRepository.java`
- `src/main/java/com/hyrrapp/modules/support/quality/repository/QualityFormRepository.java`
- `src/main/java/com/hyrrapp/modules/support/quality/repository/QualityFormVersionRepository.java`
- `src/main/java/com/hyrrapp/modules/support/quality/repository/QualityReviewDisputeRepository.java`
- `src/main/java/com/hyrrapp/modules/support/quality/repository/QualityReviewRepository.java`
- `src/main/java/com/hyrrapp/modules/support/quality/service/impl/AgentScorecardServiceImpl.java`
  - Methods: getAgentScorecard
- `src/main/java/com/hyrrapp/modules/support/quality/service/impl/QualityCalibrationServiceImpl.java`
  - Methods: listCalibrationSessions, getCalibrationSession, createCalibrationSession, recordComparisons, completeCalibrationSession
- `src/main/java/com/hyrrapp/modules/support/quality/service/impl/QualityDashboardServiceImpl.java`
  - Methods: getDashboardMetrics
- `src/main/java/com/hyrrapp/modules/support/quality/service/impl/QualityFormServiceImpl.java`
  - Methods: listForms, getForm, createForm, updateForm, publishForm, retireForm, getFormVersions, getFormVersion
- `src/main/java/com/hyrrapp/modules/support/quality/service/impl/QualityReviewDisputeServiceImpl.java`
  - Methods: searchDisputes, getDispute, getDisputesForReview, submitDispute, adjudicateDispute
- `src/main/java/com/hyrrapp/modules/support/quality/service/impl/QualityReviewServiceImpl.java`
  - Methods: searchReviews, getReview, getReviewsForTicket, assignReview, saveDraft, submitReview, approveReview, rejectReview, getCriterionResponses
- `src/main/java/com/hyrrapp/modules/support/quality/service/impl/ResolutionAccuracyServiceImpl.java`
  - Methods: recordAccuracy, getAccuracyAssessment
