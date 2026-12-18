# Module 103 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/support-audit-sensitive-access-evidence-integrity-catalog.json`
```json
{
  "$schema": "https://json-schema.hyrrapp.com/v1/support-audit-sensitive-access-evidence-integrity-catalog.json",
  "catalogVersion": "1.0.0",
  "module": "103",
  "phase": "Phase 21 — Security, Privacy & Compliance",
  "system": "HirrApp Enterprise Support System",
  "title": "Support Audit Service, Sensitive Access Monitoring & Evidence Integrity",
  "lastUpdated": "2026-11-15T12:05:00Z",
  "summary": {
    "moduleCode": "MOD-103",
    "primaryDomain": "SUPPORT_AUDIT_SENSITIVE_ACCESS_EVIDENCE_INTEGRITY",
    "totalDomains": 4,
    "domains": [
      "CENTRALIZED_AUDIT_LOGGING",
      "SENSITIVE_ACCESS_MONITORING",
      "SUSPICIOUS_ACTIVITY_DETECTION",
      "EVIDENCE_TAMPER_INTEGRITY"
    ],
    "supportedEventCategories": [
      "AUTHENTICATION",
      "AUTHORIZATION",
      "SENSITIVE_ACCESS",
      "ADMINISTRATIVE_CHANGE",
      "DATA_EXPORT",
      "PRIVACY_OPERATION",
      "RETENTION_OPERATION",
      "SECURITY_CONFIGURATION",
      "AUDIT_ACCESS",
      "INTEGRITY_VERIFICATION"
    ],
    "supportedEventOutcomes": [
      "SUCCESS",
      "DENIED",
      "FAILURE",
      "PARTIAL",
      "PENDING"
    ],
    "alertLifecycleStates": [
      "OPEN",
      "ACKNOWLEDGED",
      "INVESTIGATING",
      "RESOLVED",
      "FALSE_POSITIVE"
    ],
    "integrityVerificationStatuses": [
      "VERIFIED",
      "TAMPER_DETECTED",
      "ERROR"
    ],
    "detectionRuleSeverities": [
      "LOW",
      "MEDIUM",
      "HIGH",
      "CRITICAL"
    ]
  },
  "invariants": [
    "Authoritative Server-Side Context: Actor identity and permissions are resolved exclusively from authenticated server context, never request bodies",
    "Cryptographic Hash Chaining: Each event is immutably linked to the previous record hash via deterministic canonical SHA-256 hashing",
    "Auditor Zero-Mutation Guard: Support Auditor roles have full inspection visibility with strictly zero alert modification or rule mutation privileges",
    "Tenant Boundary Scoping: Company-scoped callers can search and view audit evidence only within their assigned tenant boundary",
    "Audit-the-Audit System: Queries, exports, integrity checks, and investigations of the audit system itself are recorded in the audit trail without recursion",
    "Data Minimization & Privacy Protection: Passwords, raw credentials, payment cards, and unnecessary personal data are strictly redacted prior to persistence",
    "Explainable Suspicious Activity Alerts: Rule detections reference concrete underlying event sequences and do not claim unproven malicious intent",
    "Deterministic Tamper Evidence: Any alteration to historical event payloads, timestamps, sequence numbers, or hash links is detected during verification"
  ],
  "defaultDetectionRules": [
    {
      "ruleId": "RULE-DENIED-SPIKE",
      "ruleName": "Rapid Denied Access Spike",
      "ruleCategory": "AUTHORIZATION",
      "threshold": 5,
      "windowMinutes": 15,
      "applicableEvents": [
        "ACCESS_DENIED",
        "AUTHENTICATION_FAILED"
      ],
      "severity": "HIGH",
      "isEnabled": true
    },
    {
      "ruleId": "RULE-BULK-EXPORT",
      "ruleName": "High-Volume Data Export Generation",
      "ruleCategory": "DATA_EXPORT",
      "threshold": 3,
      "windowMinutes": 60,
      "applicableEvents": [
        "EXPORT_REQUEST_CREATED",
        "EXPORT_FILE_DOWNLOADED"
      ],
      "severity": "MEDIUM",
      "isEnabled": true
    },
    {
      "ruleId": "RULE-CROSS-TENANT",
      "ruleName": "Multiple Cross-Tenant Access Attempts",
      "ruleCategory": "AUTHORIZATION",
      "threshold": 3,
      "windowMinutes": 30,
      "applicableEvents": [
        "CROSS_TENANT_ACCESS_BLOCKED",
        "ACCESS_DENIED"
      ],
      "severity": "HIGH",
      "isEnabled": true
    },
    {
      "ruleId": "RULE-AUDIT-INSPECTION",
      "ruleName": "Repeated Unauthorized Audit Inspection Attempts",
      "ruleCategory": "AUDIT_ACCESS",
      "threshold": 3,
      "windowMinutes": 15,
      "applicableEvents": [
        "AUDIT_ACCESS_DENIED",
        "UNAUTHORIZED_INTEGRITY_CHECK"
      ],
      "severity": "CRITICAL",
      "isEnabled": true
    },
    {
      "ruleId": "RULE-INTEGRITY-TAMPER",
      "ruleName": "Cryptographic Hash Chain Tamper Alert",
      "ruleCategory": "INTEGRITY_VERIFICATION",
      "threshold": 1,
      "windowMinutes": 1440,
      "applicableEvents": [
        "TAMPER_DETECTED",
        "HASH_CHAIN_MISMATCH"
      ],
      "severity": "CRITICAL",
      "isEnabled": true
    }
  ]
}
```

## Database Migrations
- `src/main/resources/db/manual/V295_17__support_audit_sensitive_access_evidence_integrity.sql` (tables: support_audit_platform_events, support_audit_suspicious_alerts, support_audit_integrity_runs, support_audit_detection_rules)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/config/SecurityConfig.java`
  - Methods: securityFilterChain, authenticationManager, passwordEncoder, csrfTokenRepository, corsConfigurationSource
- `src/main/java/com/hyrrapp/modules/support/audit/platform/controller/SupportAuditPlatformController.java`
  - Endpoints: /api/v1/support/audit-platform/api/v1/support/audit-platform, /api/v1/support/audit-platform/events, /api/v1/support/audit-platform/events/{eventId}, /api/v1/support/audit-platform/sensitive-access/summary, /api/v1/support/audit-platform/alerts, /api/v1/support/audit-platform/alerts/{alertId}, /api/v1/support/audit-platform/alerts/{alertId}/status, /api/v1/support/audit-platform/integrity/verify, /api/v1/support/audit-platform/integrity/runs, /api/v1/support/audit-platform/integrity/runs/{runId}, /api/v1/support/audit-platform/rules, /api/v1/support/audit-platform/rules/{ruleId}, /api/v1/support/audit-platform/catalog
  - Methods: recordEvent, searchEvents, getEvent, getSensitiveAccessSummary, listAlerts, getAlert, updateAlertStatus, runIntegrityVerification, listIntegrityRuns, getIntegrityRun, listDetectionRules, updateDetectionRule, getCatalog
- `src/main/java/com/hyrrapp/modules/support/audit/platform/dto/AuditDetectionRuleDto.java`
- `src/main/java/com/hyrrapp/modules/support/audit/platform/dto/AuditEventPageResponse.java`
- `src/main/java/com/hyrrapp/modules/support/audit/platform/dto/AuditIntegrityRunDto.java`
- `src/main/java/com/hyrrapp/modules/support/audit/platform/dto/AuditPlatformCatalogDto.java`
- `src/main/java/com/hyrrapp/modules/support/audit/platform/dto/RecordAuditEventRequest.java`
- `src/main/java/com/hyrrapp/modules/support/audit/platform/dto/SearchAuditEventsRequest.java`
- `src/main/java/com/hyrrapp/modules/support/audit/platform/dto/SensitiveAccessSummaryDto.java`
- `src/main/java/com/hyrrapp/modules/support/audit/platform/dto/SupportAuditEventDto.java`
- `src/main/java/com/hyrrapp/modules/support/audit/platform/dto/SuspiciousAlertDto.java`
- `src/main/java/com/hyrrapp/modules/support/audit/platform/dto/TriggerIntegrityVerificationRequest.java`
- `src/main/java/com/hyrrapp/modules/support/audit/platform/dto/UpdateAlertStatusRequest.java`
- `src/main/java/com/hyrrapp/modules/support/audit/platform/dto/UpdateDetectionRuleRequest.java`
- `src/main/java/com/hyrrapp/modules/support/audit/platform/entity/SupportAuditDetectionRuleEntity.java`
- `src/main/java/com/hyrrapp/modules/support/audit/platform/entity/SupportAuditIntegrityRunEntity.java`
- `src/main/java/com/hyrrapp/modules/support/audit/platform/entity/SupportAuditPlatformEventEntity.java`
  - Methods: onPreUpdate, onPreRemove
- `src/main/java/com/hyrrapp/modules/support/audit/platform/entity/SupportAuditSuspiciousAlertEntity.java`
- `src/main/java/com/hyrrapp/modules/support/audit/platform/repository/SupportAuditDetectionRuleRepository.java`
- `src/main/java/com/hyrrapp/modules/support/audit/platform/repository/SupportAuditIntegrityRunRepository.java`
- `src/main/java/com/hyrrapp/modules/support/audit/platform/repository/SupportAuditPlatformEventRepository.java`
- `src/main/java/com/hyrrapp/modules/support/audit/platform/repository/SupportAuditSuspiciousAlertRepository.java`
- `src/main/java/com/hyrrapp/modules/support/audit/platform/service/SupportAuditPlatformService.java`
- `src/main/java/com/hyrrapp/modules/support/audit/platform/service/impl/SupportAuditPlatformServiceImpl.java`
  - Constants: GENESIS_HASH = "0000000000000000000000000000000000000000000000000000000000000000"; VALID_CATEGORIES = Set.of(
            "AUTHENTICATION", "AUTHORIZATION", "SENSITIVE_ACCESS", "ADMINISTRATIVE_CHANGE",
            "DATA_EXPORT", "PRIVACY_OPERATION", "RETENTION_OPERATION", "SECURITY_CONFIGURATION",
            "AUDIT_ACCESS", "INTEGRITY_VERIFICATION"
    ); VALID_OUTCOMES = Set.of(
            "SUCCESS", "DENIED", "FAILURE", "PARTIAL", "PENDING"
    ); VALID_ALERT_STATUSES = Set.of(
            "OPEN", "ACKNOWLEDGED", "INVESTIGATING", "RESOLVED", "FALSE_POSITIVE"
    ); SENSITIVE_KEYS = Set.of(
            "password", "token", "secret", "apikey", "credential", "creditcard", "cvv", "auth"
    )
  - Methods: init, recordEvent, stampIntegrity, computeRecordHash, searchAuditEvents, getAuditEvent, getSensitiveAccessSummary, listSuspiciousAlerts, getSuspiciousAlert, updateAlertStatus, runIntegrityVerification, getIntegrityRun, listRecentIntegrityRuns, listDetectionRules, updateDetectionRule, getCatalog
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
