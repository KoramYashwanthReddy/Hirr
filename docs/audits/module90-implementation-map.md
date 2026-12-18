# Module 90 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/quality-improvement-coaching-optimization-catalog.json`
```json
{
  "module": {
    "id": 90,
    "code": "MODULE-90",
    "name": "Quality Improvement Plans, Agent Coaching & Support Process Optimization",
    "phase": 18,
    "phaseName": "Customer Success & Quality Assurance",
    "status": "ACTIVE",
    "version": "1.0.0"
  },
  "capabilities": {
    "qualityImprovementPlans": {
      "enabled": true,
      "nonDisciplinaryPrinciple": true,
      "planTypes": [
        "INDIVIDUAL_AGENT_IMPROVEMENT",
        "TEAM_PERFORMANCE_IMPROVEMENT",
        "SUPPORT_PROCESS_IMPROVEMENT",
        "KNOWLEDGE_OR_TRAINING_IMPROVEMENT",
        "CUSTOMER_EXPERIENCE_IMPROVEMENT",
        "QUALITY_CONTROL_IMPROVEMENT"
      ],
      "lifecycleStates": [
        "DRAFT",
        "PENDING_APPROVAL",
        "APPROVED",
        "ACTIVE",
        "ON_HOLD",
        "UNDER_REVIEW",
        "COMPLETED",
        "CANCELLED"
      ],
      "completionRequiresVerification": true,
      "inconclusiveOutcomePreserved": true
    },
    "measurableObjectivesAndActions": {
      "enabled": true,
      "measurementDirections": [
        "INCREASE",
        "DECREASE",
        "MAINTAIN_RANGE",
        "PROCESS_COMPLETION"
      ],
      "measurementSources": [
        "MODULE_88_QUALITY_SCORECARD",
        "MODULE_88_ACCURACY_RATE",
        "MODULE_89_CSAT_AVERAGE",
        "MODULE_89_CES_AVERAGE",
        "MODULE_89_REPEAT_CONTACT_RATE",
        "OPERATIONAL_SLA_ADHERENCE",
        "CUSTOM_VERIFIED_METRIC"
      ],
      "actionLifecycleStates": [
        "OPEN",
        "IN_PROGRESS",
        "BLOCKED",
        "COMPLETED",
        "CANCELLED"
      ],
      "requiresCompletionEvidence": true
    },
    "agentCoachingWorkflows": {
      "enabled": true,
      "sessionTypes": [
        "QUALITY_REVIEW_COACHING",
        "TROUBLESHOOTING_COACHING",
        "COMMUNICATION_COACHING",
        "KNOWLEDGE_COACHING",
        "CUSTOMER_EXPERIENCE_COACHING",
        "PROCESS_ADHERENCE_COACHING",
        "GENERAL_DEVELOPMENT"
      ],
      "lifecycleStates": [
        "PLANNED",
        "SCHEDULED",
        "IN_PROGRESS",
        "COMPLETED",
        "CANCELLED",
        "RESCHEDULED"
      ],
      "privateManagerNotesSeparated": true,
      "agentVisibleAgreedActions": true,
      "timezoneAware": true
    },
    "evidenceProvenance": {
      "enabled": true,
      "module88Reused": true,
      "module89Reused": true,
      "engineDuplicationProhibited": true,
      "sourceAccessRestrictionsEnforced": true
    },
    "followUpAssessments": {
      "enabled": true,
      "outcomes": [
        "ACHIEVED",
        "PARTIALLY_ACHIEVED",
        "NOT_ACHIEVED",
        "INSUFFICIENT_DATA",
        "NOT_APPLICABLE"
      ],
      "beforeAfterComparison": true,
      "zeroBaselineHandledSafely": true,
      "independentVerificationEnforced": true
    },
    "processOptimization": {
      "enabled": true,
      "lifecycleStates": [
        "DRAFT",
        "SUBMITTED",
        "UNDER_REVIEW",
        "APPROVED",
        "REJECTED",
        "PLANNED",
        "IN_PROGRESS",
        "VALIDATING",
        "COMPLETED",
        "ROLLED_BACK",
        "CANCELLED"
      ],
      "riskAssessmentRequired": true,
      "rollbackAuditTracked": true,
      "automaticUntrustedExecutionProhibited": true
    },
    "securityAndGovernance": {
      "auditorZeroMutationGuard": true,
      "roleSupportAuditorReadOnly": true,
      "separationOfDutiesEnforced": true,
      "authorCannotApproveOwnProposal": true,
      "agentCannotApproveOwnVerification": true,
      "tenantIsolationStrict": true,
      "tamperEvidentAuditLedger": true
    }
  },
  "roles": {
    "SUPER_ADMIN": [
      "VIEW_ALL",
      "MANAGE_ALL",
      "APPROVE_PLANS",
      "APPROVE_PROCESS",
      "VERIFY_OUTCOMES",
      "VIEW_PRIVATE_NOTES"
    ],
    "ADMIN": [
      "VIEW_ALL",
      "MANAGE_ALL",
      "APPROVE_PLANS",
      "APPROVE_PROCESS",
      "VERIFY_OUTCOMES",
      "VIEW_PRIVATE_NOTES"
    ],
    "SUPPORT_ADMIN": [
      "VIEW_ALL",
      "MANAGE_PLANS",
      "APPROVE_PLANS",
      "APPROVE_PROCESS",
      "VERIFY_OUTCOMES",
      "VIEW_PRIVATE_NOTES"
    ],
    "SUPPORT_MANAGER": [
      "VIEW_TEAM_PLANS",
      "CREATE_PLANS",
      "APPROVE_PLANS",
      "SCHEDULE_COACHING",
      "VIEW_PRIVATE_NOTES",
      "VERIFY_OUTCOMES"
    ],
    "SUPPORT_TEAM_LEAD": [
      "VIEW_TEAM_PLANS",
      "CREATE_PLANS",
      "SCHEDULE_COACHING",
      "VIEW_PRIVATE_NOTES"
    ],
    "CUSTOMER_SUCCESS_MANAGER": [
      "VIEW_COMPANY_PLANS",
      "CREATE_PROCESS_PROPOSALS"
    ],
    "SUPPORT_QUALITY_AUDITOR": [
      "VIEW_ALL",
      "VIEW_EVIDENCE"
    ],
    "SUPPORT_AGENT": [
      "VIEW_OWN_PLAN",
      "VIEW_OWN_COACHING",
      "VIEW_AGENT_VISIBLE_NOTES",
      "UPDATE_OWN_ACTIONS"
    ],
    "SUPPORT_AUDITOR": [
      "READ_ONLY_AUDIT_ALL",
      "ZERO_MUTATION"
    ]
  }
}
```

## Database Migrations
- `src/main/resources/db/manual/V295_4__quality_improvement_plans_agent_coaching_process_optimization.sql` (tables: qip_plans, qip_objectives, qip_actions, qip_coaching_sessions, qip_evidence_references, qip_assessments, qip_process_initiatives, qip_process_approvals, qip_process_rollbacks, qip_audit_events)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
- `src/main/java/com/hyrrapp/modules/support/improvement/controller/ImprovementCoachingController.java`
  - Endpoints: /api/v1/support/improvement/api/v1/support/improvement, /api/v1/support/improvement/dashboard, /api/v1/support/improvement/plans, /api/v1/support/improvement/plans/{id}, /api/v1/support/improvement/plans/{id}/submit, /api/v1/support/improvement/plans/{id}/approve, /api/v1/support/improvement/plans/{id}/reject, /api/v1/support/improvement/plans/{id}/activate, /api/v1/support/improvement/plans/{id}/hold, /api/v1/support/improvement/plans/{id}/resume, /api/v1/support/improvement/plans/{id}/cancel, /api/v1/support/improvement/plans/{id}/complete, /api/v1/support/improvement/plans/{id}/objectives, /api/v1/support/improvement/objectives/{id}, /api/v1/support/improvement/plans/{id}/actions, /api/v1/support/improvement/actions/{id}/status, /api/v1/support/improvement/actions, /api/v1/support/improvement/coaching/sessions, /api/v1/support/improvement/coaching/sessions/{id}, /api/v1/support/improvement/coaching/sessions/{id}/reschedule, /api/v1/support/improvement/coaching/sessions/{id}/cancel, /api/v1/support/improvement/coaching/sessions/{id}/complete, /api/v1/support/improvement/plans/{id}/evidence, /api/v1/support/improvement/plans/{id}/assessments, /api/v1/support/improvement/assessments/{id}/verify, /api/v1/support/improvement/assessments, /api/v1/support/improvement/process/proposals, /api/v1/support/improvement/process/proposals/{id}, /api/v1/support/improvement/process/proposals/{id}/review, /api/v1/support/improvement/process/proposals/{id}/pilot, /api/v1/support/improvement/process/proposals/{id}/complete, /api/v1/support/improvement/process/proposals/{id}/rollback
  - Methods: getDashboard, searchPlans, getPlan, createPlan, updatePlan, submitPlan, approvePlan, rejectPlan, activatePlan, holdPlan, resumePlan, cancelPlan, completePlan, addObjective, updateObjective, getObjectivesByPlan, addAction, updateActionStatus, searchActions, scheduleSession, getSession, rescheduleSession, cancelSession, completeSession, searchSessions
- `src/main/java/com/hyrrapp/modules/support/improvement/entity/CoachingSessionEntity.java`
- `src/main/java/com/hyrrapp/modules/support/improvement/entity/EvidenceReferenceEntity.java`
- `src/main/java/com/hyrrapp/modules/support/improvement/entity/FollowUpAssessmentEntity.java`
- `src/main/java/com/hyrrapp/modules/support/improvement/entity/ImprovementActionEntity.java`
- `src/main/java/com/hyrrapp/modules/support/improvement/entity/ImprovementAuditEventEntity.java`
- `src/main/java/com/hyrrapp/modules/support/improvement/entity/ImprovementObjectiveEntity.java`
- `src/main/java/com/hyrrapp/modules/support/improvement/entity/ImprovementPlanEntity.java`
- `src/main/java/com/hyrrapp/modules/support/improvement/entity/ProcessApprovalEntity.java`
- `src/main/java/com/hyrrapp/modules/support/improvement/entity/ProcessInitiativeEntity.java`
- `src/main/java/com/hyrrapp/modules/support/improvement/entity/ProcessRollbackEntity.java`
- `src/main/java/com/hyrrapp/modules/support/improvement/repository/CoachingSessionRepository.java`
- `src/main/java/com/hyrrapp/modules/support/improvement/repository/EvidenceReferenceRepository.java`
- `src/main/java/com/hyrrapp/modules/support/improvement/repository/FollowUpAssessmentRepository.java`
- `src/main/java/com/hyrrapp/modules/support/improvement/repository/ImprovementActionRepository.java`
- `src/main/java/com/hyrrapp/modules/support/improvement/repository/ImprovementAuditEventRepository.java`
- `src/main/java/com/hyrrapp/modules/support/improvement/repository/ImprovementObjectiveRepository.java`
- `src/main/java/com/hyrrapp/modules/support/improvement/repository/ImprovementPlanRepository.java`
- `src/main/java/com/hyrrapp/modules/support/improvement/repository/ProcessApprovalRepository.java`
- `src/main/java/com/hyrrapp/modules/support/improvement/repository/ProcessInitiativeRepository.java`
- `src/main/java/com/hyrrapp/modules/support/improvement/repository/ProcessRollbackRepository.java`
- `src/main/java/com/hyrrapp/modules/support/improvement/service/impl/AgentCoachingServiceImpl.java`
  - Methods: scheduleSession, rescheduleSession, cancelSession, completeSession, getSession, searchSessions
- `src/main/java/com/hyrrapp/modules/support/improvement/service/impl/EvidenceIntegrationServiceImpl.java`
  - Methods: attachEvidence, getEvidenceByPlan
- `src/main/java/com/hyrrapp/modules/support/improvement/service/impl/FollowUpAssessmentServiceImpl.java`
  - Methods: recordAssessment, verifyAssessment, getAssessmentsByPlan, searchAssessments
- `src/main/java/com/hyrrapp/modules/support/improvement/service/impl/ImprovementDashboardServiceImpl.java`
  - Methods: getDashboard
- `src/main/java/com/hyrrapp/modules/support/improvement/service/impl/ImprovementObjectiveServiceImpl.java`
  - Methods: addObjective, updateObjective, getObjectivesByPlan, addAction, updateActionStatus, getActionsByPlan, searchActions
- `src/main/java/com/hyrrapp/modules/support/improvement/service/impl/ImprovementPlanServiceImpl.java`
  - Methods: createPlan, getPlan, updatePlan, submitPlan, approvePlan, rejectPlan, activatePlan, holdPlan, resumePlan, cancelPlan, completePlan, searchPlans
- `src/main/java/com/hyrrapp/modules/support/improvement/service/impl/ProcessOptimizationServiceImpl.java`
  - Methods: createProposal, reviewProposal, startPilot, completeInitiative, rollbackInitiative, getInitiative, searchInitiatives
