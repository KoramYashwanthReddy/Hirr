# Module 105 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/support-incident-response-access-reviews-evidence-catalog.json`
```json
{
  "module": "MODULE_105",
  "name": "Security Incident Response, Access Reviews & Compliance Evidence Management",
  "phase": "PHASE_21_SECURITY_PRIVACY_COMPLIANCE",
  "version": "1.0.0",
  "domains": [
    {
      "code": "SECURITY_INCIDENT_RESPONSE",
      "name": "Security Incident Response & Lifecycle Management",
      "description": "Detection signal intake, deduplication, triage, investigation, containment actions, remediation tracking, timeline audit, and formal incident closure."
    },
    {
      "code": "ACCESS_REVIEWS",
      "name": "Periodic Access Reviews & Remediation",
      "description": "Quarterly and on-demand campaigns for reviewing privileged roles (SUPER_ADMIN, ADMIN, SUPPORT_ADMIN), service identities, and sensitive permissions with separation of duties."
    },
    {
      "code": "COMPLIANCE_EVIDENCE_MANAGEMENT",
      "name": "Compliance Evidence Collection & Integrity Verification",
      "description": "Traceable collection of system-generated and uploaded control evidence, SHA-256 checksum verification, control mapping, review workflows, and auditable data exports."
    }
  ],
  "incidentCategories": [
    "UNAUTHORIZED_ACCESS",
    "PRIVILEGE_ESCALATION",
    "SUSPICIOUS_AUTH",
    "CREDENTIAL_EXPOSURE",
    "ACCOUNT_COMPROMISE",
    "API_ABUSE",
    "SENSITIVE_DATA_EXPOSURE",
    "KEY_MANAGEMENT_FAILURE",
    "AUDIT_INTEGRITY_FAILURE",
    "INTEGRATION_COMPROMISE"
  ],
  "incidentLifecycleStates": [
    "NEW",
    "TRIAGED",
    "INVESTIGATING",
    "CONTAINMENT_IN_PROGRESS",
    "CONTAINED",
    "REMEDIATION_IN_PROGRESS",
    "RECOVERY_IN_PROGRESS",
    "RESOLVED",
    "CLOSED",
    "FALSE_POSITIVE"
  ],
  "accessReviewScopes": [
    "GLOBAL_PRIVILEGED",
    "COMPANY_SCOPED",
    "SUPPORT_ADMIN",
    "SERVICE_IDENTITY",
    "SENSITIVE_PERMISSIONS"
  ],
  "accessReviewDecisions": [
    "APPROVE",
    "REVOKE",
    "MODIFY",
    "ESCALATE",
    "INSUFFICIENT_INFORMATION"
  ],
  "complianceControls": [
    {
      "controlId": "CTRL-AC-01",
      "title": "Privileged Role Authorization & Periodic Access Review",
      "category": "ACCESS_CONTROL",
      "frequency": "QUARTERLY"
    },
    {
      "controlId": "CTRL-AC-02",
      "title": "Machine-to-Machine Service Identity Scope Validation",
      "category": "ACCESS_CONTROL",
      "frequency": "SEMI_ANNUAL"
    },
    {
      "controlId": "CTRL-IR-01",
      "title": "Security Incident Identification, Containment & Remediation",
      "category": "INCIDENT_RESPONSE",
      "frequency": "CONTINUOUS"
    },
    {
      "controlId": "CTRL-AU-01",
      "title": "Tamper-Evident Audit Logging & Cryptographic Integrity",
      "category": "AUDIT_LOGGING",
      "frequency": "CONTINUOUS"
    },
    {
      "controlId": "CTRL-SC-01",
      "title": "AES-256-GCM Application Data Encryption & Key Rotation",
      "category": "CRYPTOGRAPHY_KEYS",
      "frequency": "ANNUAL"
    },
    {
      "controlId": "CTRL-DP-01",
      "title": "Privacy Data Retention, Redaction & Secure Deletion",
      "category": "DATA_PROTECTION",
      "frequency": "CONTINUOUS"
    }
  ],
  "securityInvariants": [
    "INV-SEC-OPS-01: Incident status transitions must strictly follow allowed state machine progressions; direct transitions from NEW to CLOSED are prohibited.",
    "INV-SEC-OPS-02: Marking an incident as FALSE_POSITIVE requires documented justification and identity of the triaging investigator.",
    "INV-SEC-OPS-03: Separation of duties in Access Reviews: Reviewers are strictly prohibited from approving their own privileged access assignments.",
    "INV-SEC-OPS-04: Revocation decisions must be verified against actual authorization state before marking remediation status as EXECUTED.",
    "INV-SEC-OPS-05: Compliance evidence records must compute and store a SHA-256 cryptographic checksum upon ingestion and verify integrity before verification.",
    "INV-SEC-OPS-06: Auditor Zero-Mutation Guard: ROLE_SUPPORT_AUDITOR and ROLE_SUPPORT_QUALITY_AUDITOR have zero mutation permissions across incidents, reviews, and evidence.",
    "INV-SEC-OPS-07: OWASP formula injection neutralization must prepend single-quote escapes to fields starting with '=', '+', '-', '@', '\\t', '\\r' in exports.",
    "INV-SEC-OPS-08: Cross-tenant boundary isolation: Company administrators are strictly confined to their company's incidents, reviews, and evidence."
  ]
}
```

## Database Migrations
- `src/main/resources/db/manual/V295_19__security_incident_response_access_reviews_compliance_evidence.sql` (tables: support_security_incidents, support_security_incident_events, support_security_incident_notes, support_security_incident_actions, support_security_access_review_campaigns, support_security_access_review_items, support_security_compliance_evidence)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
- `src/main/java/com/hyrrapp/modules/support/security/operations/controller/SupportSecurityOperationsController.java`
  - Endpoints: /api/v1/support/security-operations/api/v1/support/security-operations, /api/v1/support/security-operations/catalog, /api/v1/support/security-operations/incidents, /api/v1/support/security-operations/incidents/{reference}, /api/v1/support/security-operations/incidents/{reference}/transition, /api/v1/support/security-operations/incidents/{reference}/notes, /api/v1/support/security-operations/incidents/{reference}/actions, /api/v1/support/security-operations/access-reviews/campaigns, /api/v1/support/security-operations/access-reviews/campaigns/{campaignId}/items, /api/v1/support/security-operations/access-reviews/campaigns/{campaignId}/progress, /api/v1/support/security-operations/access-reviews/items/{itemId}/decision, /api/v1/support/security-operations/evidence, /api/v1/support/security-operations/evidence/{evidenceId}/verify, /api/v1/support/security-operations/evidence/{evidenceId}/review, /api/v1/support/security-operations/evidence/export
  - Methods: getCatalog, searchIncidents, createIncident, getIncidentDetail, transitionStatus, addNote, recordAction, listCampaigns, createCampaign, listCampaignItems, getCampaignProgress, submitDecision, listEvidence, registerEvidence, verifyEvidenceIntegrity, reviewEvidence, exportEvidenceCsv
- `src/main/java/com/hyrrapp/modules/support/security/operations/dto/AccessReviewCampaignDto.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/dto/AccessReviewItemDto.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/dto/AddIncidentNoteRequest.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/dto/CampaignProgressSummaryDto.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/dto/ComplianceEvidenceDto.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/dto/CreateReviewCampaignRequest.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/dto/CreateSecurityIncidentRequest.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/dto/IncidentActionDto.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/dto/IncidentDetailDto.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/dto/IncidentEventDto.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/dto/IncidentNoteDto.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/dto/RecordIncidentActionRequest.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/dto/RegisterEvidenceRequest.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/dto/ReviewEvidenceRequest.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/dto/SearchIncidentsRequest.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/dto/SecurityIncidentDto.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/dto/SecurityOperationsCatalogDto.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/dto/SubmitReviewDecisionRequest.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/dto/TransitionIncidentStatusRequest.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/dto/VerifyEvidenceResultDto.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/entity/SupportAccessReviewCampaignEntity.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/entity/SupportAccessReviewItemEntity.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/entity/SupportComplianceEvidenceEntity.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/entity/SupportIncidentActionEntity.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/entity/SupportIncidentEventEntity.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/entity/SupportIncidentNoteEntity.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/entity/SupportSecurityIncidentEntity.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/repository/SupportAccessReviewCampaignRepository.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/repository/SupportAccessReviewItemRepository.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/repository/SupportComplianceEvidenceRepository.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/repository/SupportIncidentActionRepository.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/repository/SupportIncidentEventRepository.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/repository/SupportIncidentNoteRepository.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/repository/SupportSecurityIncidentRepository.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/service/SupportAccessReviewService.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/service/SupportComplianceEvidenceService.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/service/SupportSecurityIncidentService.java`
- `src/main/java/com/hyrrapp/modules/support/security/operations/service/impl/SupportAccessReviewServiceImpl.java`
  - Methods: createCampaign, listCampaigns, listCampaignItems, submitDecision, getCampaignProgress
- `src/main/java/com/hyrrapp/modules/support/security/operations/service/impl/SupportComplianceEvidenceServiceImpl.java`
  - Methods: registerEvidence, listEvidence, verifyEvidenceIntegrity, reviewEvidence, exportEvidenceCsv
- `src/main/java/com/hyrrapp/modules/support/security/operations/service/impl/SupportSecurityIncidentServiceImpl.java`
  - Constants: CATALOG_RESOURCE_PATH = "architecture/support-incident-response-access-reviews-evidence-catalog.json"; ALLOWED_TRANSITIONS = Map.of(
            "NEW", Set.of("TRIAGED", "INVESTIGATING", "FALSE_POSITIVE"),
            "TRIAGED", Set.of("INVESTIGATING", "CONTAINMENT_IN_PROGRESS", "FALSE_POSITIVE"),
            "INVESTIGATING", Set.of("CONTAINMENT_IN_PROGRESS", "REMEDIATION_IN_PROGRESS", "RESOLVED", "FALSE_POSITIVE"),
            "CONTAINMENT_IN_PROGRESS", Set.of("CONTAINED", "INVESTIGATING"),
            "CONTAINED", Set.of("REMEDIATION_IN_PROGRESS", "INVESTIGATING"),
            "REMEDIATION_IN_PROGRESS", Set.of("RECOVERY_IN_PROGRESS", "RESOLVED", "INVESTIGATING"),
            "RECOVERY_IN_PROGRESS", Set.of("RESOLVED", "INVESTIGATING"),
            "RESOLVED", Set.of("CLOSED", "INVESTIGATING"),
            "FALSE_POSITIVE", Set.of("INVESTIGATING"),
            "CLOSED", Set.of("INVESTIGATING")
    )
  - Methods: createIncident, transitionStatus, addNote, recordAction, getIncidentDetail, searchIncidents, getCatalog
