# Module 102 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/privacy-requests-retention-redaction-deletion-catalog.json`
```json
{
  "$schema": "https://json-schema.hyrrapp.com/v1/privacy-requests-retention-redaction-deletion-catalog.json",
  "catalogVersion": "1.0.0",
  "module": "102",
  "phase": "Phase 21 — Security, Privacy & Compliance",
  "system": "HirrApp Enterprise Support System",
  "title": "Privacy Requests, Data Retention, Redaction & Secure Deletion",
  "lastUpdated": "2026-11-15T11:42:00Z",
  "summary": {
    "moduleCode": "MOD-102",
    "primaryDomain": "PRIVACY_REQUESTS_RETENTION_REDACTION_DELETION",
    "totalDomains": 4,
    "domains": [
      "PRIVACY_REQUESTS",
      "RETENTION_GOVERNANCE",
      "SECURE_DELETION_REDACTION",
      "LEGAL_HOLDS"
    ],
    "supportedRequestCategories": [
      "ACCESS",
      "EXPORT",
      "CORRECTION",
      "DELETION",
      "RESTRICTION",
      "REDACTION",
      "RETENTION_REVIEW",
      "INQUIRY"
    ],
    "requestLifecycleStates": [
      "SUBMITTED",
      "IDENTITY_VERIFICATION_REQUIRED",
      "VERIFIED",
      "UNDER_REVIEW",
      "APPROVED",
      "PROCESSING",
      "COMPLETED",
      "PARTIALLY_COMPLETED",
      "REJECTED",
      "CANCELLED",
      "FAILED"
    ],
    "supportedRetentionAnchors": [
      "RECORD_CREATION",
      "LAST_ACTIVITY",
      "CASE_CLOSURE",
      "ACCOUNT_CLOSURE"
    ],
    "supportedPostRetentionActions": [
      "SECURE_DELETE",
      "ANONYMIZE",
      "FIELD_REDACT",
      "RESTRICT_ACCESS"
    ]
  },
  "invariants": [
    "Authoritative Identity Verification: Sensitive personal data disclosure or erasure requires independent identity verification",
    "Explicit Lifecycle State Machine: Privacy requests follow deterministic transitions; unauthorized jumps are strictly rejected",
    "Legal Hold Preservation Override: Valid active legal holds strictly prevent retention purges and deletion operations",
    "Non-Destructive Dry Run: Retention eligibility dry runs compute candidate counts without mutating or deleting production records",
    "Dependency-Aware Deletion: Foreign-key constraints and multi-party records are handled via anonymization or field redaction",
    "Idempotency and Partial Failure Transparency: Destructive operations are safe to retry; partial completion is reported truthfully",
    "Auditor Zero-Mutation Guard: Support Auditors have comprehensive inspection visibility with strictly zero approval or deletion privileges",
    "Privacy-Preserving Audit Trail: Privacy audit logs preserve evidence of the action without unnecessarily retaining deleted personal data"
  ],
  "defaultRetentionPolicies": [
    {
      "policyId": "RET-POL-TICKETS",
      "policyName": "Standard Support Ticket Retention",
      "resourceCategory": "SUPPORT_TICKETS",
      "retentionDurationDays": 730,
      "retentionAnchor": "CASE_CLOSURE",
      "postRetentionAction": "ANONYMIZE"
    },
    {
      "policyId": "RET-POL-ATTACHMENTS",
      "policyName": "Temporary Attachment Retention",
      "resourceCategory": "ATTACHMENTS",
      "retentionDurationDays": 180,
      "retentionAnchor": "RECORD_CREATION",
      "postRetentionAction": "SECURE_DELETE"
    },
    {
      "policyId": "RET-POL-EXPORTS",
      "policyName": "Auditable Data Export Retention",
      "resourceCategory": "EXECUTIVE_EXPORTS",
      "retentionDurationDays": 7,
      "retentionAnchor": "RECORD_CREATION",
      "postRetentionAction": "SECURE_DELETE"
    }
  ]
}
```

## Database Migrations
- `src/main/resources/db/manual/V295_16__privacy_requests_data_retention_redaction_deletion.sql` (tables: support_privacy_requests, support_privacy_retention_policies, support_privacy_legal_holds, support_privacy_audit_events)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/config/SecurityConfig.java`
  - Methods: securityFilterChain, authenticationManager, passwordEncoder, csrfTokenRepository, corsConfigurationSource
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
- `src/main/java/com/hyrrapp/modules/support/privacy/controller/SupportPrivacyLifecycleController.java`
  - Endpoints: /api/v1/support/privacy/api/v1/support/privacy, /api/v1/support/privacy/api/v1/support/privacy/lifecycle, /api/v1/support/privacy/requests, /api/v1/support/privacy/requests/{requestId}, /api/v1/support/privacy/requests/{requestId}/verify-identity, /api/v1/support/privacy/requests/{requestId}/review, /api/v1/support/privacy/requests/{requestId}/process, /api/v1/support/privacy/discovery, /api/v1/support/privacy/policies, /api/v1/support/privacy/policies/{policyId}/evaluate, /api/v1/support/privacy/policies/{policyId}/execute, /api/v1/support/privacy/holds, /api/v1/support/privacy/holds/{holdId}/release, /api/v1/support/privacy/events, /api/v1/support/privacy/catalog
  - Methods: createPrivacyRequest, listPrivacyRequests, getPrivacyRequest, verifyIdentity, reviewPrivacyRequest, processPrivacyRequest, discoverPersonalData, listRetentionPolicies, createOrUpdateRetentionPolicy, evaluateRetentionPolicy, executeRetentionPolicy, listLegalHolds, createLegalHold, releaseLegalHold, listAuditEvents, getPrivacyCatalog
- `src/main/java/com/hyrrapp/modules/support/privacy/dto/CreateLegalHoldRequest.java`
- `src/main/java/com/hyrrapp/modules/support/privacy/dto/CreatePrivacyRequest.java`
- `src/main/java/com/hyrrapp/modules/support/privacy/dto/CreateRetentionPolicyRequest.java`
- `src/main/java/com/hyrrapp/modules/support/privacy/dto/DataDiscoverySummaryDto.java`
- `src/main/java/com/hyrrapp/modules/support/privacy/dto/ExecuteRetentionRequest.java`
- `src/main/java/com/hyrrapp/modules/support/privacy/dto/LegalHoldDto.java`
- `src/main/java/com/hyrrapp/modules/support/privacy/dto/PrivacyAuditEventDto.java`
- `src/main/java/com/hyrrapp/modules/support/privacy/dto/PrivacyCatalogDto.java`
- `src/main/java/com/hyrrapp/modules/support/privacy/dto/PrivacyRequestSummaryDto.java`
- `src/main/java/com/hyrrapp/modules/support/privacy/dto/ProcessPrivacyRequest.java`
- `src/main/java/com/hyrrapp/modules/support/privacy/dto/ReleaseLegalHoldRequest.java`
- `src/main/java/com/hyrrapp/modules/support/privacy/dto/RetentionEvaluationResultDto.java`
- `src/main/java/com/hyrrapp/modules/support/privacy/dto/RetentionExecutionResultDto.java`
- `src/main/java/com/hyrrapp/modules/support/privacy/dto/RetentionPolicyDto.java`
- `src/main/java/com/hyrrapp/modules/support/privacy/dto/ReviewPrivacyRequest.java`
- `src/main/java/com/hyrrapp/modules/support/privacy/dto/VerifyPrivacyIdentityRequest.java`
- `src/main/java/com/hyrrapp/modules/support/privacy/entity/SupportPrivacyAuditEventEntity.java`
- `src/main/java/com/hyrrapp/modules/support/privacy/entity/SupportPrivacyLegalHoldEntity.java`
- `src/main/java/com/hyrrapp/modules/support/privacy/entity/SupportPrivacyRequestEntity.java`
- `src/main/java/com/hyrrapp/modules/support/privacy/entity/SupportPrivacyRetentionPolicyEntity.java`
- `src/main/java/com/hyrrapp/modules/support/privacy/repository/SupportPrivacyAuditEventRepository.java`
- `src/main/java/com/hyrrapp/modules/support/privacy/repository/SupportPrivacyLegalHoldRepository.java`
- `src/main/java/com/hyrrapp/modules/support/privacy/repository/SupportPrivacyRequestRepository.java`
- `src/main/java/com/hyrrapp/modules/support/privacy/repository/SupportPrivacyRetentionPolicyRepository.java`
- `src/main/java/com/hyrrapp/modules/support/privacy/service/SupportPrivacyLifecycleService.java`
- `src/main/java/com/hyrrapp/modules/support/privacy/service/impl/SupportPrivacyLifecycleServiceImpl.java`
  - Constants: VALID_CATEGORIES = Set.of(
            "ACCESS_EXPORT", "RECTIFICATION", "ERASURE", "RESTRICTION",
            "OBJECTION", "AUTOMATED_DECISION_OPT_OUT", "THIRD_PARTY_REVOCATION", "CONSENT_WITHDRAWAL"
    ); VALID_ANCHORS = Set.of(
            "RECORD_CREATION", "LAST_ACTIVITY", "CASE_CLOSURE", "ACCOUNT_CLOSURE"
    ); VALID_POST_ACTIONS = Set.of(
            "SECURE_DELETE", "ANONYMIZE", "FIELD_REDACT", "RESTRICT_ACCESS"
    )
  - Methods: init, createPrivacyRequest, listPrivacyRequests, getPrivacyRequest, verifyIdentity, reviewPrivacyRequest, processPrivacyRequest, discoverPersonalData, listRetentionPolicies, createOrUpdateRetentionPolicy, evaluateRetentionPolicy, executeRetentionPolicy, listLegalHolds, createLegalHold, releaseLegalHold, listAuditEvents, getPrivacyCatalog
