# Module 82 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/intelligent-ticket-triage-catalog.json`
```json
{
  "$schema": "http://json-schema.org/draft-07/schema#",
  "module": {
    "id": 82,
    "phase": 17,
    "canonicalTitle": "Intelligent Ticket Classification, Duplicate Detection & Routing Recommendations",
    "description": "Enterprise-grade intelligent ticket analysis subsystem providing automated categorization, deterministic and semantic duplicate detection, and workload-aware routing recommendations with human review loops.",
    "migration": "V293_1__intelligent_ticket_classification_duplicate_detection_and_routing_recommendations.sql"
  },
  "classificationStatuses": [
    "PENDING",
    "SUGGESTED",
    "ACCEPTED",
    "CORRECTED",
    "REJECTED",
    "FAILED"
  ],
  "duplicateRelationshipTypes": [
    "STRONG_DUPLICATE",
    "POSSIBLE_RELATED",
    "WEAK_MATCH",
    "CONFIRMED_DUPLICATE",
    "NOT_DUPLICATE",
    "DISMISSED"
  ],
  "routingRecommendationStatuses": [
    "GENERATED",
    "ACCEPTED",
    "REJECTED",
    "SUPERSEDED",
    "NO_ELIGIBLE_CANDIDATE"
  ],
  "supportedMethods": [
    "AI_ASSISTED",
    "RULE_BASED_FALLBACK",
    "HEURISTIC_TEXT_MATCH"
  ],
  "securityRoles": {
    "requestAnalysis": [
      "ROLE_SUPER_ADMIN",
      "ROLE_ADMIN",
      "ROLE_SUPPORT_ADMIN",
      "ROLE_SUPPORT_MANAGER",
      "ROLE_SUPPORT_LEAD",
      "ROLE_SUPPORT_AGENT",
      "ROLE_TECHNICAL_SUPPORT_SPECIALIST",
      "ROLE_BILLING_SUPPORT_SPECIALIST"
    ],
    "reviewClassification": [
      "ROLE_SUPER_ADMIN",
      "ROLE_ADMIN",
      "ROLE_SUPPORT_ADMIN",
      "ROLE_SUPPORT_MANAGER",
      "ROLE_SUPPORT_LEAD",
      "ROLE_SUPPORT_AGENT"
    ],
    "reviewDuplicates": [
      "ROLE_SUPER_ADMIN",
      "ROLE_ADMIN",
      "ROLE_SUPPORT_ADMIN",
      "ROLE_SUPPORT_MANAGER",
      "ROLE_SUPPORT_LEAD",
      "ROLE_SUPPORT_AGENT"
    ],
    "reviewRouting": [
      "ROLE_SUPER_ADMIN",
      "ROLE_ADMIN",
      "ROLE_SUPPORT_ADMIN",
      "ROLE_SUPPORT_MANAGER",
      "ROLE_SUPPORT_LEAD"
    ],
    "viewAudit": [
      "ROLE_SUPER_ADMIN",
      "ROLE_ADMIN",
      "ROLE_SUPPORT_ADMIN",
      "ROLE_SUPPORT_MANAGER",
      "ROLE_SUPPORT_AUDITOR",
      "ROLE_SUPPORT_QUALITY_AUDITOR"
    ]
  }
}
```

## Database Migrations
- `src/main/resources/db/manual/V293_1__intelligent_ticket_classification_duplicate_detection_and_routing_recommendations.sql` (tables: support_ticket_classifications, support_ticket_classification_history, support_ticket_duplicate_candidates, support_ticket_routing_recommendations, support_ticket_triage_audit_logs)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
- `src/main/java/com/hyrrapp/modules/support/triage/controller/TicketTriageController.java`
  - Endpoints: /api/v1/support/triage/api/v1/support/triage, /api/v1/support/triage/tickets/{ticketReference}/overview, /api/v1/support/triage/tickets/{ticketReference}/run-full, /api/v1/support/triage/tickets/{ticketReference}/classification, /api/v1/support/triage/tickets/{ticketReference}/classification/history, /api/v1/support/triage/tickets/{ticketReference}/classification/{classificationId}/review, /api/v1/support/triage/tickets/{ticketReference}/duplicates/detect, /api/v1/support/triage/tickets/{ticketReference}/duplicates, /api/v1/support/triage/tickets/{ticketReference}/duplicates/{candidateId}/review, /api/v1/support/triage/tickets/{ticketReference}/routing-recommendations, /api/v1/support/triage/tickets/{ticketReference}/routing-recommendations/{recommendationId}/decision, /api/v1/support/triage/metrics
  - Methods: getTriageOverview, runFullTriage, requestClassification, getLatestClassification, getClassificationHistory, reviewClassification, detectDuplicates, getDuplicates, reviewDuplicate, generateRoutingRecommendations, getRoutingRecommendations, decideRoutingRecommendation, getWorkspaceMetrics
- `src/main/java/com/hyrrapp/modules/support/triage/dto/DecisionRoutingRecommendationRequest.java`
- `src/main/java/com/hyrrapp/modules/support/triage/dto/ReviewClassificationRequest.java`
- `src/main/java/com/hyrrapp/modules/support/triage/dto/ReviewDuplicateCandidateRequest.java`
- `src/main/java/com/hyrrapp/modules/support/triage/dto/TicketClassificationResponse.java`
- `src/main/java/com/hyrrapp/modules/support/triage/dto/TicketDuplicateCandidateResponse.java`
- `src/main/java/com/hyrrapp/modules/support/triage/dto/TicketRoutingRecommendationResponse.java`
- `src/main/java/com/hyrrapp/modules/support/triage/dto/TicketTriageOverviewResponse.java`
- `src/main/java/com/hyrrapp/modules/support/triage/dto/TriageWorkspaceMetricsResponse.java`
- `src/main/java/com/hyrrapp/modules/support/triage/entity/TicketClassificationEntity.java`
- `src/main/java/com/hyrrapp/modules/support/triage/entity/TicketClassificationHistoryEntity.java`
- `src/main/java/com/hyrrapp/modules/support/triage/entity/TicketDuplicateCandidateEntity.java`
- `src/main/java/com/hyrrapp/modules/support/triage/entity/TicketRoutingRecommendationEntity.java`
- `src/main/java/com/hyrrapp/modules/support/triage/entity/TicketTriageAuditLogEntity.java`
- `src/main/java/com/hyrrapp/modules/support/triage/repository/TicketClassificationHistoryRepository.java`
- `src/main/java/com/hyrrapp/modules/support/triage/repository/TicketClassificationRepository.java`
- `src/main/java/com/hyrrapp/modules/support/triage/repository/TicketDuplicateCandidateRepository.java`
- `src/main/java/com/hyrrapp/modules/support/triage/repository/TicketRoutingRecommendationRepository.java`
- `src/main/java/com/hyrrapp/modules/support/triage/repository/TicketTriageAuditLogRepository.java`
- `src/main/java/com/hyrrapp/modules/support/triage/service/TicketClassificationService82.java`
- `src/main/java/com/hyrrapp/modules/support/triage/service/TicketDuplicateDetectionService.java`
- `src/main/java/com/hyrrapp/modules/support/triage/service/TicketRoutingRecommendationService.java`
- `src/main/java/com/hyrrapp/modules/support/triage/service/TicketTriageOrchestrationService.java`
- `src/main/java/com/hyrrapp/modules/support/triage/service/impl/TicketClassificationServiceImpl82.java`
  - Methods: requestClassification, getLatestClassification, getClassificationHistory, reviewClassification
- `src/main/java/com/hyrrapp/modules/support/triage/service/impl/TicketDuplicateDetectionServiceImpl.java`
  - Methods: detectDuplicates, getDuplicateCandidates, reviewCandidate
- `src/main/java/com/hyrrapp/modules/support/triage/service/impl/TicketRoutingRecommendationServiceImpl.java`
  - Methods: generateRecommendations, getRecommendations, decideRecommendation
- `src/main/java/com/hyrrapp/modules/support/triage/service/impl/TicketTriageOrchestrationServiceImpl.java`
  - Methods: getTriageOverview, runFullTriage, getWorkspaceMetrics
