# Module 74 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/evidence-enforcement-catalog.json`
```json
{
  "module": "74",
  "name": "Investigation Evidence, Confidentiality Controls & Authorized Enforcement",
  "phase": "15",
  "phaseName": "Trust, Safety & Confidential Investigations",
  "canonicalTitle": "Investigation Evidence, Confidentiality Controls & Authorized Enforcement",
  "specificationVersion": "1.0.0",
  "implementationType": "FULL_STACK",
  "migration": "V285_1__investigation_evidence_confidentiality_controls_and_authorized_enforcement.sql",
  "prefix": {
    "evidence": "EVD",
    "grant": "GRNT",
    "enforcement": "ENF"
  },
  "evidenceTypes": [
    "COMMUNICATION_RECORD",
    "USER_PROFILE_SNAPSHOT",
    "JOB_POSTING_SNAPSHOT",
    "REPORT_ATTACHMENT",
    "INVESTIGATOR_OBSERVATION",
    "SYSTEM_AUDIT_LOG",
    "AUTHORIZED_DOCUMENT",
    "OTHER"
  ],
  "sourceTypes": [
    "USER_SUBMITTED",
    "PLATFORM_RECORD",
    "INVESTIGATOR_OBSERVATION",
    "IMPORTED_RECORD",
    "EXTERNAL_SOURCE"
  ],
  "sensitivityLevels": [
    "STANDARD_INTERNAL",
    "CONFIDENTIAL",
    "HIGHLY_RESTRICTED"
  ],
  "evidenceStatuses": [
    "REGISTERED",
    "UNDER_REVIEW",
    "ACCEPTED_FOR_CONSIDERATION",
    "REJECTED_FOR_CONSIDERATION",
    "RESTRICTED",
    "ARCHIVED"
  ],
  "permittedOperations": [
    "VIEW_METADATA",
    "RETRIEVE_CONTENT",
    "VERIFY_INTEGRITY",
    "ALL_PERMITTED"
  ],
  "enforcementActionTypes": [
    "REMOVE_JOB_POSTING",
    "RESTRICT_COMPANY_POSTING",
    "SUSPEND_USER_MESSAGING",
    "REQUIRE_ADDITIONAL_VERIFICATION",
    "FLAG_ACCOUNT_FOR_MONITORING",
    "CLOSE_WITHOUT_ACTION"
  ],
  "enforcementStatuses": [
    "DRAFT",
    "PENDING_APPROVAL",
    "APPROVED",
    "REJECTED",
    "CANCELLED",
    "EXECUTION_PENDING",
    "EXECUTED",
    "EXECUTION_FAILED"
  ],
  "securityInvariants": {
    "evidenceNonPresumption": true,
    "cryptographicContentIntegrity": true,
    "separationOfDuties": true,
    "auditorZeroMutationGuard": true,
    "crossTenantIsolation": true,
    "idempotentExecution": true
  }
}
```

## Database Migrations
- `src/main/resources/db/manual/V285_1__investigation_evidence_confidentiality_controls_and_authorized_enforcement.sql` (tables: trust_safety_evidence_items, trust_safety_evidence_integrity_logs, trust_safety_evidence_handling_history, trust_safety_access_grants, trust_safety_enforcement_actions)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
- `src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/controller/AuthorizedEnforcementController.java`
  - Endpoints: /api/v1/support/trust-safety/enforcement/api/v1/support/trust-safety/enforcement, /api/v1/support/trust-safety/enforcement/investigations/{investigationId}/recommendations, /api/v1/support/trust-safety/enforcement/recommendations, /api/v1/support/trust-safety/enforcement/recommendations/{actionId}, /api/v1/support/trust-safety/enforcement/recommendations/{actionId}/review, /api/v1/support/trust-safety/enforcement/recommendations/{actionId}/execute
  - Methods: createRecommendation, getRecommendationsByInvestigation, getRecommendationsByStatus, getRecommendationById, reviewRecommendation, executeAction
- `src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/controller/ConfidentialityAccessController.java`
  - Endpoints: /api/v1/support/trust-safety/access-grants/api/v1/support/trust-safety/access-grants, /api/v1/support/trust-safety/access-grants/investigations/{investigationId}, /api/v1/support/trust-safety/access-grants/{grantId}/revoke
  - Methods: createAccessGrant, getGrantsByInvestigation, revokeAccessGrant
- `src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/controller/EvidenceIntegrityController.java`
  - Endpoints: /api/v1/support/trust-safety/evidence-integrity/api/v1/support/trust-safety/evidence-integrity, /api/v1/support/trust-safety/evidence-integrity/{evidenceId}/verify, /api/v1/support/trust-safety/evidence-integrity/{evidenceId}/history
  - Methods: verifyIntegrity, getIntegrityHistory
- `src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/controller/InvestigationEvidenceController.java`
  - Endpoints: /api/v1/support/trust-safety/evidence/api/v1/support/trust-safety/evidence, /api/v1/support/trust-safety/evidence/investigations/{investigationId}, /api/v1/support/trust-safety/evidence/{evidenceId}, /api/v1/support/trust-safety/evidence/{evidenceId}/sensitivity, /api/v1/support/trust-safety/evidence/{evidenceId}/history, /api/v1/support/trust-safety/evidence/{evidenceId}/download, /api/v1/support/trust-safety/evidence/dashboard-stats
  - Methods: registerEvidence, getEvidenceByInvestigation, getEvidenceById, updateMetadata, changeSensitivity, getEvidenceHistory, downloadEvidence, getDashboardStats
- `src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/dto/AccessGrantResponse.java`
- `src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/dto/ChangeSensitivityRequest.java`
- `src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/dto/CreateAccessGrantRequest.java`
- `src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/dto/CreateEnforcementRecommendationRequest.java`
- `src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/dto/EnforcementActionResponse.java`
- `src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/dto/EvidenceDashboardStatsDto.java`
- `src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/dto/EvidenceHandlingHistoryResponse.java`
- `src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/dto/EvidenceItemResponse.java`
- `src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/dto/ExecuteEnforcementActionRequest.java`
- `src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/dto/IntegrityVerificationResultResponse.java`
- `src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/dto/RegisterEvidenceRequest.java`
- `src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/dto/ReviewEnforcementRecommendationRequest.java`
- `src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/dto/RevokeAccessGrantRequest.java`
- `src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/dto/UpdateEvidenceMetadataRequest.java`
- `src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/dto/VerifyIntegrityRequest.java`
- `src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/entity/TrustSafetyAccessGrantEntity.java`
  - Methods: isExpired, isActive
- `src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/entity/TrustSafetyEnforcementActionEntity.java`
- `src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/entity/TrustSafetyEvidenceHandlingHistoryEntity.java`
- `src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/entity/TrustSafetyEvidenceIntegrityLogEntity.java`
- `src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/entity/TrustSafetyEvidenceItemEntity.java`
- `src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/repository/TrustSafetyAccessGrantRepository.java`
- `src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/repository/TrustSafetyEnforcementActionRepository.java`
- `src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/repository/TrustSafetyEvidenceItemRepository.java`
- `src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/service/impl/AuthorizedEnforcementServiceImpl.java`
  - Constants: ENFORCEMENT_COUNTER = new AtomicLong(100)
  - Methods: createRecommendation, getRecommendationsByInvestigationId, getRecommendationsByStatus, getRecommendationById, reviewRecommendation, executeAction
- `src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/service/impl/ConfidentialityAccessServiceImpl.java`
  - Constants: GRANT_COUNTER = new AtomicLong(100)
  - Methods: createAccessGrant, getGrantsByInvestigationId, revokeAccessGrant, hasActiveGrant
- `src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/service/impl/EvidenceIntegrityServiceImpl.java`
  - Methods: verifyEvidenceIntegrity, getIntegrityHistory
- `src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/service/impl/InvestigationEvidenceServiceImpl.java`
  - Constants: REFERENCE_COUNTER = new AtomicLong(100)
  - Methods: registerEvidence, getEvidenceByInvestigationId, getEvidenceById, updateEvidenceMetadata, changeSensitivity, getEvidenceHistory, retrieveEvidenceContent, getDashboardStats
