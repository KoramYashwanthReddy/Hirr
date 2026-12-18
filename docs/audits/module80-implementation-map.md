# Module 80 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/post-incident-review-catalog.json`
```json
{
  "module": {
    "id": 80,
    "phase": 16,
    "name": "Post-Incident Reviews, Root Cause Reports & Preventive Action Management",
    "canonicalTitle": "Post-Incident Reviews, Root Cause Reports & Preventive Action Management",
    "databaseMigration": "V291_1",
    "status": "IMPLEMENTED",
    "version": "1.0.0",
    "dependencies": [
      "Module 76 — Major Incident Management Service & Critical Case Coordination",
      "Module 77 — Customer Impact Assessment & Cross-Department Incident Response",
      "Module 78 — Escalation Manager Workspace, Executive Complaints & Critical Case Ownership",
      "Module 79 — Incident Communications, Service Status & Recovery Updates"
    ]
  },
  "reviewLifecycleStatuses": [
    "INITIATED",
    "INVESTIGATING",
    "REPORT_DRAFT",
    "PENDING_APPROVAL",
    "APPROVED",
    "ACTIONS_IN_PROGRESS",
    "COMPLETED",
    "BLOCKED",
    "REJECTED",
    "CANCELLED"
  ],
  "findingTypes": [
    "ROOT_CAUSE",
    "CONTRIBUTING_FACTOR",
    "DETECTION_GAP",
    "MITIGATION_GAP",
    "SYSTEMIC_CAUSE",
    "TRIGGERING_EVENT",
    "UNKNOWN_CAUSE"
  ],
  "rootCauseCategories": [
    "APPLICATION_DEFECT",
    "CONFIGURATION_ERROR",
    "INFRASTRUCTURE_FAILURE",
    "CAPACITY_LIMITATION",
    "DEPENDENCY_FAILURE",
    "DEPLOYMENT_RELEASE_ISSUE",
    "SECURITY_CONTROL_FAILURE",
    "MONITORING_DETECTION_GAP",
    "OPERATIONAL_PROCESS_FAILURE",
    "HUMAN_COORDINATION_ISSUE",
    "UNDETERMINED"
  ],
  "confidenceLevels": [
    "CONFIRMED",
    "PROBABLE",
    "HYPOTHESIS",
    "UNKNOWN"
  ],
  "actionCategories": [
    "CORRECTIVE",
    "PREVENTIVE",
    "DETECTION_IMPROVEMENT",
    "MITIGATION_IMPROVEMENT",
    "PROCESS_IMPROVEMENT"
  ],
  "actionLifecycleStatuses": [
    "OPEN",
    "IN_PROGRESS",
    "IMPLEMENTED",
    "PENDING_VERIFICATION",
    "VERIFIED",
    "CLOSED",
    "BLOCKED",
    "REJECTED_FOR_REWORK",
    "CANCELLED"
  ],
  "actionEffectivenessOutcomes": [
    "EFFECTIVE",
    "PARTIALLY_EFFECTIVE",
    "INEFFECTIVE",
    "NOT_YET_VERIFIED",
    "NOT_APPLICABLE"
  ],
  "participantRoles": [
    "REVIEW_LEAD",
    "INCIDENT_COMMANDER",
    "SCRIBE",
    "SUBJECT_MATTER_EXPERT",
    "EXECUTIVE_SPONSOR",
    "OBSERVER"
  ],
  "securityInvariants": [
    "AUDITOR_ZERO_MUTATION_GUARD",
    "FROZEN_ROADMAP_BOUNDARY_V291",
    "INDEPENDENT_ACTION_VERIFICATION",
    "APPROVED_REPORT_VERSION_LOCK",
    "REVIEW_CLOSURE_GATE_ENFORCEMENT",
    "EXPLICIT_UNCERTAINTY_REPRESENTATION",
    "TENANT_ISOLATION_PROTECTION",
    "AUTHORITATIVE_INCIDENT_REUSE"
  ]
}
```

## Database Migrations
- `src/main/resources/db/manual/V291_1__post_incident_reviews_root_cause_reports_and_preventive_action_management.sql` (tables: post_incident_reviews, review_participants, review_findings, review_timeline_annotations, review_evidence_references, review_report_versions, corrective_preventive_actions, review_audit_logs)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
- `src/main/java/com/hyrrapp/modules/support/incident/review/controller/CorrectiveActionController.java`
  - Endpoints: /api/v1/support/corrective-actions/api/v1/support/corrective-actions, /api/v1/support/corrective-actions, /api/v1/support/corrective-actions/{actionId}, /api/v1/support/corrective-actions/{actionId}/submit-verification, /api/v1/support/corrective-actions/{actionId}/verify
  - Methods: listActions, getActionById, updateAction, submitForVerification, verifyAction, deleteAction
- `src/main/java/com/hyrrapp/modules/support/incident/review/controller/PostIncidentReviewController.java`
  - Endpoints: /api/v1/support/incident-reviews/api/v1/support/incident-reviews, /api/v1/support/incident-reviews, /api/v1/support/incident-reviews/{id}, /api/v1/support/incident-reviews/reference/{reference}, /api/v1/support/incident-reviews/incident/{incidentId}, /api/v1/support/incident-reviews/{id}/lead, /api/v1/support/incident-reviews/{id}/status, /api/v1/support/incident-reviews/{id}/close, /api/v1/support/incident-reviews/{id}/closure-eligibility, /api/v1/support/incident-reviews/metrics, /api/v1/support/incident-reviews/{id}/participants, /api/v1/support/incident-reviews/{id}/participants/{participantId}, /api/v1/support/incident-reviews/{id}/audit-logs
  - Methods: createReview, getReviewById, getReviewByReference, getReviewByIncidentId, listReviews, updateReview, assignReviewLead, updateReviewStatus, closeReview, evaluateClosureEligibility, getWorkspaceMetrics, listParticipants, addParticipant, removeParticipant, getReviewAuditLogs
- `src/main/java/com/hyrrapp/modules/support/incident/review/controller/ReviewActionController.java`
  - Endpoints: /api/v1/support/incident-reviews/{reviewId}/actions/api/v1/support/incident-reviews/{reviewId}/actions, /api/v1/support/incident-reviews/{reviewId}/actions
  - Methods: createAction, listActionsForReview
- `src/main/java/com/hyrrapp/modules/support/incident/review/controller/ReviewFindingController.java`
  - Endpoints: /api/v1/support/incident-reviews/{reviewId}/findings/api/v1/support/incident-reviews/{reviewId}/findings, /api/v1/support/incident-reviews/{reviewId}/findings, /api/v1/support/incident-reviews/{reviewId}/findings/{findingId}
  - Methods: createFinding, listFindings, getFindingById, updateFinding, deleteFinding
- `src/main/java/com/hyrrapp/modules/support/incident/review/controller/ReviewReportController.java`
  - Endpoints: /api/v1/support/incident-reviews/{reviewId}/reports/api/v1/support/incident-reviews/{reviewId}/reports, /api/v1/support/incident-reviews/{reviewId}/reports/draft, /api/v1/support/incident-reviews/{reviewId}/reports/submit, /api/v1/support/incident-reviews/{reviewId}/reports/approval, /api/v1/support/incident-reviews/{reviewId}/reports/latest, /api/v1/support/incident-reviews/{reviewId}/reports/history, /api/v1/support/incident-reviews/{reviewId}/reports/version/{versionNumber}
  - Methods: saveReportDraft, submitReportForApproval, processReportApproval, getLatestReport, getReportVersionHistory, getReportByVersion
- `src/main/java/com/hyrrapp/modules/support/incident/review/controller/ReviewTimelineController.java`
  - Endpoints: /api/v1/support/incident-reviews/{reviewId}/timeline/api/v1/support/incident-reviews/{reviewId}/timeline, /api/v1/support/incident-reviews/{reviewId}/timeline, /api/v1/support/incident-reviews/{reviewId}/timeline/annotations, /api/v1/support/incident-reviews/{reviewId}/timeline/annotations/{annotationId}, /api/v1/support/incident-reviews/{reviewId}/timeline/evidence, /api/v1/support/incident-reviews/{reviewId}/timeline/evidence/{evidenceId}
  - Methods: getConsolidatedTimeline, addTimelineAnnotation, deleteTimelineAnnotation, listEvidence, attachEvidence, removeEvidence
- `src/main/java/com/hyrrapp/modules/support/incident/review/dto/AddReviewParticipantRequest.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/dto/AddTimelineAnnotationRequest.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/dto/AssignReviewLeadRequest.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/dto/AttachReviewEvidenceRequest.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/dto/ClosePostIncidentReviewRequest.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/dto/CorrectivePreventiveActionResponse.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/dto/CreateCorrectiveActionRequest.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/dto/CreatePostIncidentReviewRequest.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/dto/CreateReviewFindingRequest.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/dto/PostIncidentReviewResponse.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/dto/PostIncidentReviewWorkspaceMetricsResponse.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/dto/ReviewAuditLogResponse.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/dto/ReviewClosureEligibilityResponse.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/dto/ReviewEvidenceReferenceResponse.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/dto/ReviewFindingResponse.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/dto/ReviewParticipantResponse.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/dto/ReviewReportApprovalRequest.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/dto/ReviewReportVersionResponse.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/dto/ReviewTimelineItemResponse.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/dto/SaveReportDraftRequest.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/dto/SubmitActionForVerificationRequest.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/dto/SubmitReportForApprovalRequest.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/dto/UpdateCorrectiveActionRequest.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/dto/UpdatePostIncidentReviewRequest.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/dto/UpdateReviewFindingRequest.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/dto/VerifyCorrectiveActionRequest.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/entity/CorrectivePreventiveActionEntity.java`
  - Methods: getActionType, setActionType, getTargetDepartment, setTargetDepartment, getEvidenceOfCompletion, setEvidenceOfCompletion, getVerifiedByUserId, setVerifiedByUserId, getEffectiveness, setEffectiveness
- `src/main/java/com/hyrrapp/modules/support/incident/review/entity/PostIncidentReviewEntity.java`
  - Methods: getClosureSummary, setClosureSummary
- `src/main/java/com/hyrrapp/modules/support/incident/review/entity/ReviewAuditLogEntity.java`
  - Methods: getAction, setAction, getDetails, setDetails, getPerformedByUserId, setPerformedByUserId, getTimestamp, setTimestamp
- `src/main/java/com/hyrrapp/modules/support/incident/review/entity/ReviewEvidenceReferenceEntity.java`
  - Methods: getUploadedByUserId, setUploadedByUserId
- `src/main/java/com/hyrrapp/modules/support/incident/review/entity/ReviewFindingEntity.java`
  - Methods: getCreatedByUserId, setCreatedByUserId
- `src/main/java/com/hyrrapp/modules/support/incident/review/entity/ReviewParticipantEntity.java`
  - Methods: getParticipantName, setParticipantName, getParticipantEmail, setParticipantEmail, getRoleName, setRoleName, getContributionNotes, setContributionNotes, getAttendedReviewMeeting, setAttendedReviewMeeting
- `src/main/java/com/hyrrapp/modules/support/incident/review/entity/ReviewReportVersionEntity.java`
  - Methods: getStatus, setStatus, getAuthoredByUserId, setAuthoredByUserId, getRootCauseAnalysis, setRootCauseAnalysis, getImpactSummary, setImpactSummary, getResponseEvaluation, setResponseEvaluation, getWhatWentWell, setWhatWentWell, getWhatWentWrong, setWhatWentWrong, getDetectionEvaluation, setDetectionEvaluation, getChangeLog, setChangeLog
- `src/main/java/com/hyrrapp/modules/support/incident/review/entity/ReviewTimelineAnnotationEntity.java`
  - Methods: getTimestamp, setTimestamp, getEventSource, setEventSource, getSourceReferenceId, setSourceReferenceId, getCreatedByUserId, setCreatedByUserId
- `src/main/java/com/hyrrapp/modules/support/incident/review/repository/CorrectivePreventiveActionRepository.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/repository/PostIncidentReviewRepository.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/repository/ReviewAuditLogRepository.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/repository/ReviewEvidenceReferenceRepository.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/repository/ReviewFindingRepository.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/repository/ReviewParticipantRepository.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/repository/ReviewReportVersionRepository.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/repository/ReviewTimelineAnnotationRepository.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/service/CorrectiveActionService.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/service/PostIncidentReviewService.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/service/ReviewFindingService.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/service/ReviewReportService.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/service/ReviewTimelineService.java`
- `src/main/java/com/hyrrapp/modules/support/incident/review/service/impl/CorrectiveActionServiceImpl.java`
  - Methods: createAction, updateAction, getActionById, listActionsForReview, listActions, submitForVerification, verifyAction, deleteAction
- `src/main/java/com/hyrrapp/modules/support/incident/review/service/impl/PostIncidentReviewServiceImpl.java`
  - Methods: createReview, getReviewById, getReviewByReference, getReviewByIncidentId, listReviews, updateReview, assignReviewLead, updateReviewStatus, closeReview, evaluateClosureEligibility, getWorkspaceMetrics, listParticipants, addParticipant, removeParticipant, getReviewAuditLogs
- `src/main/java/com/hyrrapp/modules/support/incident/review/service/impl/ReviewFindingServiceImpl.java`
  - Methods: createFinding, updateFinding, getFindingById, listFindings, deleteFinding
- `src/main/java/com/hyrrapp/modules/support/incident/review/service/impl/ReviewReportServiceImpl.java`
  - Methods: saveReportDraft, submitReportForApproval, processReportApproval, getLatestReport, getReportVersionHistory, getReportByVersion
- `src/main/java/com/hyrrapp/modules/support/incident/review/service/impl/ReviewTimelineServiceImpl.java`
  - Methods: getConsolidatedTimeline, addTimelineAnnotation, deleteTimelineAnnotation, attachEvidence, listEvidence, removeEvidence
