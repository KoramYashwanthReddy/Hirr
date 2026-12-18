# Module 87 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/company-onboarding-adoption-catalog.json`
```json
{
  "module": {
    "id": 87,
    "code": "MODULE-87",
    "name": "Company Onboarding, Adoption Monitoring & Proactive Support",
    "phase": 18,
    "phaseName": "Customer Success & Quality Assurance",
    "status": "ACTIVE",
    "version": "1.0.0"
  },
  "capabilities": {
    "companyOnboardingWorkflow": {
      "enabled": true,
      "lifecycleStates": [
        "NOT_STARTED",
        "IN_PROGRESS",
        "BLOCKED",
        "COMPLETED",
        "CANCELLED"
      ],
      "reopeningAudited": true,
      "canonicalCompanyGrounding": true,
      "module86RelationshipLinked": true
    },
    "onboardingTemplates": {
      "enabled": true,
      "versioningSupported": true,
      "segments": [
        "ALL",
        "ENTERPRISE",
        "MID_MARKET",
        "SMB",
        "STARTUP"
      ],
      "statuses": [
        "DRAFT",
        "PUBLISHED",
        "RETIRED"
      ]
    },
    "milestonesAndBlockers": {
      "enabled": true,
      "milestoneStatuses": [
        "NOT_STARTED",
        "IN_PROGRESS",
        "BLOCKED",
        "COMPLETED",
        "SKIPPED"
      ],
      "requiredEnforcement": true,
      "blockerSeverities": [
        "LOW",
        "MEDIUM",
        "HIGH",
        "CRITICAL"
      ],
      "blockerStatuses": [
        "OPEN",
        "IN_PROGRESS",
        "RESOLVED",
        "CANCELLED"
      ]
    },
    "adoptionSignalCollection": {
      "enabled": true,
      "idempotencyEnforced": true,
      "categories": [
        "COMPANY_SETUP",
        "TEAM_ACTIVATION",
        "JOB_CREATION",
        "JOB_PUBLICATION",
        "RECRUITMENT_WORKFLOW",
        "PLATFORM_ENGAGEMENT",
        "SUPPORT_READINESS"
      ],
      "reportingWindows": [
        "LAST_7_DAYS",
        "LAST_30_DAYS",
        "LAST_90_DAYS"
      ]
    },
    "proactiveSupportEngine": {
      "enabled": true,
      "operators": [
        "GREATER_THAN",
        "LESS_THAN",
        "EQUALS",
        "OVERDUE_DAYS",
        "STALLED_DAYS"
      ],
      "recommendationStatuses": [
        "OPEN",
        "ACKNOWLEDGED",
        "IN_PROGRESS",
        "RESOLVED",
        "DISMISSED"
      ],
      "deduplicationWithCooldown": true,
      "explainabilityRequired": true,
      "module86FollowUpIntegration": true
    },
    "scheduledEvaluation": {
      "enabled": true,
      "manualTriggerSupported": true,
      "batchIsolation": true,
      "runHistoryPreserved": true
    }
  },
  "security": {
    "auditorZeroMutationGuard": true,
    "internalBlockerNotesRestricted": true,
    "roles": [
      "ROLE_SUPER_ADMIN",
      "ROLE_ADMIN",
      "ROLE_SUPPORT_ADMIN",
      "ROLE_SUPPORT_MANAGER",
      "ROLE_CUSTOMER_SUCCESS_MANAGER",
      "ROLE_CUSTOMER_SUCCESS_LEAD",
      "ROLE_SUPPORT_AUDITOR"
    ]
  }
}
```

## Database Migrations
- `src/main/resources/db/manual/V295_1__company_onboarding_adoption_monitoring_and_proactive_support.sql` (tables: cs_onboarding_templates, cs_onboarding_template_milestones, cs_company_onboardings, cs_company_onboarding_milestones, cs_onboarding_blockers, cs_adoption_signals, cs_adoption_metric_snapshots, cs_proactive_rules, cs_proactive_recommendations, cs_adoption_evaluation_runs)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/modules/customersuccess/controller/CompanyOnboardingController.java`
  - Endpoints: /api/v1/customer-success/api/v1/customer-success, /api/v1/customer-success/onboarding/dashboard, /api/v1/customer-success/onboarding/templates, /api/v1/customer-success/onboarding/templates/{id}, /api/v1/customer-success/onboarding/templates/{id}/publish, /api/v1/customer-success/onboarding/templates/{id}/retire, /api/v1/customer-success/onboarding, /api/v1/customer-success/onboarding/{id}, /api/v1/customer-success/onboarding/company/{companyId}, /api/v1/customer-success/onboarding/{id}/status, /api/v1/customer-success/onboarding/{id}/assign-owner, /api/v1/customer-success/onboarding/{id}/milestones, /api/v1/customer-success/onboarding/milestones/{id}/status, /api/v1/customer-success/onboarding/{id}/blockers, /api/v1/customer-success/onboarding/blockers/{id}, /api/v1/customer-success/onboarding/blockers/{id}/resolve, /api/v1/customer-success/adoption/signals, /api/v1/customer-success/adoption/company/{companyId}/summary, /api/v1/customer-success/adoption/company/{companyId}/trend, /api/v1/customer-success/adoption/company/{companyId}/collect, /api/v1/customer-success/proactive/rules, /api/v1/customer-success/proactive/rules/{id}, /api/v1/customer-success/proactive/evaluate/company/{companyId}, /api/v1/customer-success/proactive/evaluate/scheduled, /api/v1/customer-success/proactive/recommendations, /api/v1/customer-success/proactive/recommendations/{id}
  - Methods: getOnboardingDashboard, listTemplates, getTemplate, createTemplate, updateTemplate, publishTemplate, retireTemplate, startOnboarding, searchOnboardings, getOnboarding, getOnboardingForCompany, updateOnboardingStatus, assignOwner, getMilestones, updateMilestoneStatus, createBlocker, getBlockers, getBlocker, resolveBlocker, ingestSignal, getCompanyAdoptionSummary, getAdoptionTrend, collectAuthoritativeSignals, listRules, getRule
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/AdoptionEvaluationRunDto.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/AdoptionSignalDto.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/AdoptionTrendDto.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/AssignOnboardingOwnerRequest.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/AssignRelationshipOwnerRequest.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/CompanyAdoptionSummaryDto.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/CompanyOnboardingDto.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/CompanyOnboardingMilestoneDto.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/CompanyRelationshipDto.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/CreateBlockerRequest.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/CreateCompanyRelationshipRequest.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/CreateCustomerInteractionRequest.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/CreateCustomerObjectiveRequest.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/CreateFollowUpActivityRequest.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/CreateHealthAssessmentRequest.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/CreateOnboardingTemplateRequest.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/CreateProactiveRuleRequest.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/CreateRelationshipRiskRequest.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/CustomerFollowUpActivityDto.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/CustomerInteractionDto.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/CustomerObjectiveDto.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/CustomerSuccessDashboardDto.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/IngestAdoptionSignalRequest.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/OnboardingBlockerDto.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/OnboardingDashboardMetricsDto.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/OnboardingTemplateDto.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/OnboardingTemplateMilestoneDto.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/ProactiveRecommendationDto.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/ProactiveRuleDto.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/RelationshipHealthAssessmentDto.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/RelationshipOwnershipHistoryDto.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/RelationshipRiskDto.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/ResolveBlockerRequest.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/StartOnboardingRequest.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/UpdateCompanyRelationshipRequest.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/UpdateCustomerObjectiveRequest.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/UpdateFollowUpActivityRequest.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/UpdateMilestoneStatusRequest.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/UpdateOnboardingStatusRequest.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/UpdateOnboardingTemplateRequest.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/UpdateProactiveRuleRequest.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/UpdateRecommendationStatusRequest.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/dto/UpdateRelationshipRiskRequest.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/entity/AdoptionEvaluationRunEntity.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/entity/AdoptionMetricSnapshotEntity.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/entity/AdoptionSignalEntity.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/entity/CompanyOnboardingEntity.java`
  - Methods: onUpdate
- `src/main/java/com/hyrrapp/modules/customersuccess/entity/CompanyOnboardingMilestoneEntity.java`
  - Methods: onUpdate
- `src/main/java/com/hyrrapp/modules/customersuccess/entity/CompanyRelationshipEntity.java`
  - Methods: onUpdate
- `src/main/java/com/hyrrapp/modules/customersuccess/entity/CustomerFollowUpActivityEntity.java`
  - Methods: onUpdate
- `src/main/java/com/hyrrapp/modules/customersuccess/entity/CustomerInteractionEntity.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/entity/CustomerObjectiveEntity.java`
  - Methods: onUpdate
- `src/main/java/com/hyrrapp/modules/customersuccess/entity/OnboardingBlockerEntity.java`
  - Methods: onUpdate
- `src/main/java/com/hyrrapp/modules/customersuccess/entity/OnboardingTemplateEntity.java`
  - Methods: onUpdate
- `src/main/java/com/hyrrapp/modules/customersuccess/entity/OnboardingTemplateMilestoneEntity.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/entity/ProactiveRecommendationEntity.java`
  - Methods: onUpdate
- `src/main/java/com/hyrrapp/modules/customersuccess/entity/ProactiveRuleEntity.java`
  - Methods: onUpdate
- `src/main/java/com/hyrrapp/modules/customersuccess/entity/RelationshipHealthAssessmentEntity.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/entity/RelationshipOwnershipHistoryEntity.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/entity/RelationshipRiskEntity.java`
  - Methods: onUpdate
- `src/main/java/com/hyrrapp/modules/customersuccess/repository/AdoptionEvaluationRunRepository.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/repository/AdoptionMetricSnapshotRepository.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/repository/AdoptionSignalRepository.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/repository/CompanyOnboardingMilestoneRepository.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/repository/CompanyOnboardingRepository.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/repository/CompanyRelationshipRepository.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/repository/CustomerFollowUpActivityRepository.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/repository/CustomerInteractionRepository.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/repository/CustomerObjectiveRepository.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/repository/OnboardingBlockerRepository.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/repository/OnboardingTemplateMilestoneRepository.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/repository/OnboardingTemplateRepository.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/repository/ProactiveRecommendationRepository.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/repository/ProactiveRuleRepository.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/repository/RelationshipHealthAssessmentRepository.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/repository/RelationshipOwnershipHistoryRepository.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/repository/RelationshipRiskRepository.java`
- `src/main/java/com/hyrrapp/modules/customersuccess/service/impl/CompanyAdoptionServiceImpl.java`
  - Methods: ingestSignal, getCompanyAdoptionSummary, getAdoptionTrend, collectAuthoritativeSignalsForCompany
- `src/main/java/com/hyrrapp/modules/customersuccess/service/impl/CompanyOnboardingServiceImpl.java`
  - Methods: startOnboarding, getOnboarding, getOnboardingForCompany, searchOnboardings, updateOnboardingStatus, assignOnboardingOwner, getMilestones, updateMilestoneStatus, calculateProgress
- `src/main/java/com/hyrrapp/modules/customersuccess/service/impl/CustomerFollowUpServiceImpl.java`
  - Methods: createFollowUp, getFollowUp, updateFollowUp, getFollowUpsForRelationship, getFollowUpsForCompany, getOverdueFollowUps
- `src/main/java/com/hyrrapp/modules/customersuccess/service/impl/CustomerInteractionServiceImpl.java`
  - Methods: recordInteraction, getInteraction, getInteractionsForRelationship, getInteractionsForCompany
- `src/main/java/com/hyrrapp/modules/customersuccess/service/impl/CustomerObjectiveServiceImpl.java`
  - Methods: createObjective, getObjective, updateObjective, getObjectivesForRelationship, getObjectivesForCompany
- `src/main/java/com/hyrrapp/modules/customersuccess/service/impl/CustomerSuccessDashboardServiceImpl.java`
  - Methods: getDashboardMetrics
- `src/main/java/com/hyrrapp/modules/customersuccess/service/impl/CustomerSuccessRelationshipServiceImpl.java`
  - Methods: createRelationship, getRelationship, getRelationshipByCompanyId, updateRelationship, assignOwner, getOwnershipHistory, searchRelationships, toDto
- `src/main/java/com/hyrrapp/modules/customersuccess/service/impl/OnboardingBlockerServiceImpl.java`
  - Methods: createBlocker, getBlockers, getBlocker, resolveBlocker
- `src/main/java/com/hyrrapp/modules/customersuccess/service/impl/OnboardingTemplateServiceImpl.java`
  - Methods: listTemplates, getTemplate, createTemplate, updateTemplate, publishTemplate, retireTemplate, selectTemplateForCompany, toDto, toMilestoneDto
- `src/main/java/com/hyrrapp/modules/customersuccess/service/impl/ProactiveSupportEngineServiceImpl.java`
  - Methods: listRules, getRule, createRule, updateRule, evaluateCompany, runScheduledEvaluation, searchRecommendations, getRecommendation, updateRecommendation, getDashboardMetrics, isTriggered, getEvidence, getExplanation, getRecommendedAction
- `src/main/java/com/hyrrapp/modules/customersuccess/service/impl/RelationshipHealthServiceImpl.java`
  - Methods: createAssessment, getLatestAssessment, getAssessmentHistory
- `src/main/java/com/hyrrapp/modules/customersuccess/service/impl/RelationshipRiskServiceImpl.java`
  - Methods: createRisk, getRisk, updateRisk, getRisksForRelationship, getRisksForCompany
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
