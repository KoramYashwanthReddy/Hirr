# Module 79 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/incident-communications-status-catalog.json`
```json
{
  "module": {
    "id": 79,
    "phase": 16,
    "name": "Incident Communications, Service Status & Recovery Updates",
    "canonicalTitle": "Incident Communications, Service Status & Recovery Updates",
    "status": "IMPLEMENTED",
    "version": "1.0.0",
    "dependencies": [
      "Module 76 — Major Incident Management Service & Critical Case Coordination",
      "Module 77 — Customer Impact Assessment & Cross-Department Incident Response",
      "Module 78 — Escalation Manager Workspace, Executive Complaints & Critical Case Ownership"
    ]
  },
  "communicationTypes": [
    "INITIAL_ACKNOWLEDGEMENT",
    "INVESTIGATION_UPDATE",
    "SERVICE_DEGRADATION_UPDATE",
    "MITIGATION_UPDATE",
    "RECOVERY_UPDATE",
    "RESOLUTION_ANNOUNCEMENT",
    "CORRECTION",
    "CLOSURE_NOTICE"
  ],
  "visibilityClassifications": [
    "INTERNAL_ONLY",
    "AFFECTED_CUSTOMERS",
    "AUTHENTICATED_CUSTOMERS",
    "PUBLIC_STATUS"
  ],
  "intendedAudiences": [
    "INTERNAL_STAFF",
    "AFFECTED_CUSTOMERS",
    "AUTHENTICATED_USERS",
    "PUBLIC"
  ],
  "lifecycleStatuses": [
    "DRAFT",
    "PENDING_APPROVAL",
    "APPROVED",
    "PUBLISHED",
    "SCHEDULED",
    "REJECTED",
    "WITHDRAWN",
    "CORRECTED",
    "EXPIRED"
  ],
  "serviceStatuses": [
    "OPERATIONAL",
    "DEGRADED_PERFORMANCE",
    "PARTIAL_OUTAGE",
    "MAJOR_OUTAGE",
    "UNDER_MAINTENANCE"
  ],
  "recoveryStages": [
    "INVESTIGATION",
    "MITIGATION_APPLIED",
    "RECOVERY_UNDERWAY",
    "RECOVERY_VERIFIED",
    "SERVICE_RESTORED",
    "INCIDENT_RESOLVED"
  ],
  "verificationStatuses": [
    "NOT_STARTED",
    "IN_PROGRESS",
    "PARTIALLY_VERIFIED",
    "FULLY_VERIFIED"
  ],
  "deliveryChannels": [
    "EMAIL",
    "IN_APP_BANNER",
    "WEBHOOK",
    "SLACK_OPS_CHANNEL",
    "SMS_URGENT"
  ],
  "deliveryStatuses": [
    "QUEUED",
    "SENT",
    "DELIVERED",
    "FAILED",
    "RETRY_PENDING",
    "UNKNOWN"
  ],
  "securityInvariants": [
    "AUDITOR_ZERO_MUTATION_GUARD",
    "FROZEN_ROADMAP_BOUNDARY_V290",
    "SEPARATION_OF_DUTIES_RULE",
    "APPROVED_VERSION_LOCK",
    "PUBLIC_STATUS_ISOLATION",
    "AUTHORITATIVE_LIFECYCLE_CONSISTENCY",
    "OPTIMISTIC_LOCKING_CONCURRENCY",
    "INTERNAL_NOTES_LEAKAGE_PREVENTION"
  ]
}
```

## Database Migrations
- `src/main/resources/db/manual/V290_1__incident_communications_service_status_and_recovery_updates.sql` (tables: incident_communications, incident_communication_versions, incident_communication_approvals, incident_service_statuses, incident_recovery_updates, incident_communication_delivery_records, incident_publication_audit_records)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/config/SecurityConfig.java`
  - Methods: securityFilterChain, authenticationManager, passwordEncoder, csrfTokenRepository, corsConfigurationSource
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
- `src/main/java/com/hyrrapp/modules/support/incident/communication/controller/IncidentCommunicationController.java`
  - Endpoints: /api/v1/support/incident-communications/api/v1/support/incident-communications, /api/v1/support/incident-communications, /api/v1/support/incident-communications/{id}, /api/v1/support/incident-communications/reference/{reference}, /api/v1/support/incident-communications/{id}/submit-approval, /api/v1/support/incident-communications/{id}/approval, /api/v1/support/incident-communications/{id}/publication, /api/v1/support/incident-communications/{id}/withdrawal, /api/v1/support/incident-communications/{id}/correction, /api/v1/support/incident-communications/{id}/versions, /api/v1/support/incident-communications/{id}/approvals, /api/v1/support/incident-communications/{id}/delivery-records, /api/v1/support/incident-communications/metrics
  - Methods: createDraft, getCommunicationById, getCommunicationByReference, searchCommunications, updateDraft, submitForApproval, reviewApproval, publishCommunication, withdrawCommunication, correctCommunication, getVersions, getApprovals, getDeliveryRecords, getMetrics
- `src/main/java/com/hyrrapp/modules/support/incident/communication/controller/IncidentRecoveryUpdateController.java`
  - Endpoints: /api/v1/support/incident-recovery-updates/api/v1/support/incident-recovery-updates, /api/v1/support/incident-recovery-updates, /api/v1/support/incident-recovery-updates/{id}, /api/v1/support/incident-recovery-updates/incident/{incidentId}, /api/v1/support/incident-recovery-updates/{id}/publication
  - Methods: createRecoveryUpdate, getRecoveryUpdateById, getRecoveryUpdatesByIncidentId, searchRecoveryUpdates, updateRecoveryUpdate, publishRecoveryUpdate
- `src/main/java/com/hyrrapp/modules/support/incident/communication/controller/IncidentServiceStatusController.java`
  - Endpoints: /api/v1/support/incident-service-statuses/api/v1/support/incident-service-statuses, /api/v1/support/incident-service-statuses, /api/v1/support/incident-service-statuses/{serviceName}
  - Methods: getAllStatuses, getStatusByName, updateServiceStatus
- `src/main/java/com/hyrrapp/modules/support/incident/communication/controller/PublicStatusPageController.java`
  - Methods: getPublicStatusOverview, getPublicIncidentAdvisory
- `src/main/java/com/hyrrapp/modules/support/incident/communication/dto/CorrectCommunicationRequest.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/dto/CreateCommunicationDraftRequest.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/dto/CreateRecoveryUpdateRequest.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/dto/DispatchNotificationRequest.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/dto/IncidentCommunicationApprovalResponse.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/dto/IncidentCommunicationDeliveryRecordResponse.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/dto/IncidentCommunicationResponse.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/dto/IncidentCommunicationVersionResponse.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/dto/IncidentCommunicationsWorkspaceMetricsResponse.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/dto/IncidentPublicationAuditRecordResponse.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/dto/IncidentRecoveryUpdateResponse.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/dto/IncidentServiceStatusResponse.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/dto/PublicIncidentAdvisoryResponse.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/dto/PublicServiceStatusOverviewResponse.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/dto/PublishCommunicationRequest.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/dto/PublishRecoveryUpdateRequest.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/dto/ReviewApprovalRequest.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/dto/SubmitForApprovalRequest.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/dto/UpdateCommunicationDraftRequest.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/dto/UpdateRecoveryUpdateRequest.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/dto/UpdateServiceStatusRequest.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/dto/WithdrawCommunicationRequest.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/entity/IncidentCommunicationApprovalEntity.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/entity/IncidentCommunicationDeliveryRecordEntity.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/entity/IncidentCommunicationEntity.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/entity/IncidentCommunicationVersionEntity.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/entity/IncidentPublicationAuditRecordEntity.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/entity/IncidentRecoveryUpdateEntity.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/entity/IncidentServiceStatusEntity.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/repository/IncidentCommunicationApprovalRepository.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/repository/IncidentCommunicationDeliveryRecordRepository.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/repository/IncidentCommunicationRepository.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/repository/IncidentCommunicationVersionRepository.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/repository/IncidentPublicationAuditRecordRepository.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/repository/IncidentRecoveryUpdateRepository.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/repository/IncidentServiceStatusRepository.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/service/IncidentCommunicationService.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/service/IncidentRecoveryUpdateService.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/service/IncidentServiceStatusService.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/service/PublicStatusPageService.java`
- `src/main/java/com/hyrrapp/modules/support/incident/communication/service/impl/IncidentCommunicationServiceImpl.java`
  - Methods: createDraft, getCommunicationById, getCommunicationByReference, searchCommunications, updateDraft, submitForApproval, reviewApproval, publishCommunication, withdrawCommunication, correctCommunication, getCommunicationVersions, getCommunicationApprovals, getDeliveryRecords, getWorkspaceMetrics
- `src/main/java/com/hyrrapp/modules/support/incident/communication/service/impl/IncidentRecoveryUpdateServiceImpl.java`
  - Methods: createRecoveryUpdate, getRecoveryUpdateById, getRecoveryUpdatesByIncidentId, searchRecoveryUpdates, updateRecoveryUpdate, publishRecoveryUpdate
- `src/main/java/com/hyrrapp/modules/support/incident/communication/service/impl/IncidentServiceStatusServiceImpl.java`
  - Methods: getAllServiceStatuses, getServiceStatusByName, updateServiceStatus
- `src/main/java/com/hyrrapp/modules/support/incident/communication/service/impl/PublicStatusPageServiceImpl.java`
  - Methods: getPublicStatusOverview, getPublicIncidentAdvisory
