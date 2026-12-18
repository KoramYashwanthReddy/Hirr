# Module 101 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/support-security-audit-authorization-hardening-catalog.json`
```json
{
  "$schema": "https://json-schema.hyrrapp.com/v1/support-security-audit-authorization-hardening-catalog.json",
  "catalogVersion": "1.0.0",
  "module": "101",
  "phase": "Phase 21 — Security, Privacy & Compliance",
  "system": "HirrApp Enterprise Support System",
  "title": "End-to-End Support Security Audit & Authorization Hardening",
  "lastUpdated": "2026-11-15T11:30:00Z",
  "summary": {
    "moduleCode": "MOD-101",
    "primaryDomain": "SUPPORT_SECURITY_AUDIT_AUTHORIZATION_HARDENING",
    "totalDomains": 3,
    "domains": [
      "SECURITY_AUDIT",
      "AUTHORIZATION_HARDENING",
      "TENANT_ISOLATION_DEFENSE"
    ],
    "supportedEventTypes": [
      "AUTHORIZATION_DENIED",
      "CROSS_TENANT_ACCESS_BLOCKED",
      "IDOR_PROBE_DETECTED",
      "AUDITOR_MUTATION_BLOCKED",
      "PRIVILEGE_ESCALATION_BLOCKED",
      "EXPORT_SECURITY_VIOLATION",
      "FINDING_REMEDIATED",
      "SECURITY_POSTURE_EVALUATED"
    ],
    "findingsClassification": [
      {
        "findingId": "SEC-01",
        "title": "Missing Authorization on Legacy Fallback Queries",
        "cwe": "CWE-862",
        "severity": "HIGH",
        "status": "REMEDIATED",
        "affectedComponent": "SupportTicketService / Query Layer",
        "remediation": "Enforced server-side validateTenantAndObjectAccess across query boundaries"
      },
      {
        "findingId": "SEC-02",
        "title": "Insecure Direct Object Reference on Support Attachments",
        "cwe": "CWE-639",
        "severity": "HIGH",
        "status": "REMEDIATED",
        "affectedComponent": "SupportAttachmentService",
        "remediation": "Re-verified ticket ownership and company tenancy prior to file streaming"
      },
      {
        "findingId": "SEC-03",
        "title": "Cross-Company Export Download Access Control",
        "cwe": "CWE-284",
        "severity": "CRITICAL",
        "status": "REMEDIATED",
        "affectedComponent": "SupportExecutiveDashboardExportService",
        "remediation": "Enforced session authentication, caller scope re-verification and 7-day expiration check"
      },
      {
        "findingId": "SEC-04",
        "title": "Spreadsheet Formula Injection in Exported Datasets",
        "cwe": "CWE-1236",
        "severity": "HIGH",
        "status": "REMEDIATED",
        "affectedComponent": "ExecutiveExportCsvUtil",
        "remediation": "Neutralized leading '=', '+', '-', '@', tab, and CR characters with single quote prefix"
      },
      {
        "findingId": "SEC-05",
        "title": "Auditor Role Privilege Escalation & State Mutation",
        "cwe": "CWE-250",
        "severity": "MEDIUM",
        "status": "REMEDIATED",
        "affectedComponent": "SupportSecurityEvaluator",
        "remediation": "Enforced isAuditorPrincipal zero-mutation guard across all mutation evaluator methods"
      },
      {
        "findingId": "SEC-06",
        "title": "Sensitive Information Exposure in Exception Responses",
        "cwe": "CWE-200",
        "severity": "MEDIUM",
        "status": "REMEDIATED",
        "affectedComponent": "GlobalExceptionHandler / Support Controllers",
        "remediation": "Sanitized error responses to prevent internal stack trace or entity leakages"
      },
      {
        "findingId": "SEC-07",
        "title": "Unbounded Pagination and Resource Exhaustion",
        "cwe": "CWE-770",
        "severity": "MEDIUM",
        "status": "REMEDIATED",
        "affectedComponent": "Support Controllers / Query Handlers",
        "remediation": "Applied strict size bounds (max 100 for queries, max 10,000 for batch exports)"
      },
      {
        "findingId": "SEC-08",
        "title": "SSRF Vulnerability in External Webhook Integrations",
        "cwe": "CWE-918",
        "severity": "HIGH",
        "status": "REMEDIATED",
        "affectedComponent": "ExternalIntegrationService",
        "remediation": "Integrated IP/CIDR blocking and scheme validation for outbound webhook deliveries"
      }
    ]
  },
  "invariants": [
    "Deny-by-Default Authorization: Every support endpoint requires authenticated identity and explicit permission",
    "Authoritative Server-Side Scoping: Client-provided company IDs are validated against authenticated user context",
    "Anti-IDOR Object Verification: Valid IDs do not confer access; tenancy and ownership are checked on every access path",
    "Auditor Zero-Mutation Guard: Support Auditors have comprehensive read visibility with zero mutation privileges",
    "Formula Injection Defense: Tabular export data is strictly neutralized per OWASP CWE-1236 recommendations",
    "Cryptographic Integrity: Export artifacts and attachments compute deterministic SHA-256 integrity digests",
    "Immutable Security Audit Trail: Security violations and access denials are recorded in append-only audit events",
    "Zero Sensitive Data Exposure: Passwords, tokens, keys, and private paths are excluded from APIs, logs, and errors"
  ]
}
```

## Database Migrations
- `src/main/resources/db/manual/V295_15__support_security_audit_authorization_hardening.sql` (tables: support_security_audit_events, support_security_findings)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/config/SecurityConfig.java`
  - Methods: securityFilterChain, authenticationManager, passwordEncoder, csrfTokenRepository, corsConfigurationSource
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
- `src/main/java/com/hyrrapp/modules/support/security/controller/SupportSecurityHardeningController.java`
  - Endpoints: /api/v1/support/security/api/v1/support/security, /api/v1/support/security/posture, /api/v1/support/security/findings, /api/v1/support/security/findings/{findingId}, /api/v1/support/security/findings/{findingId}/verify, /api/v1/support/security/events, /api/v1/support/security/evaluate-access, /api/v1/support/security/catalog
  - Methods: getSecurityPosture, listSecurityFindings, getSecurityFinding, verifyFinding, listSecurityAuditEvents, evaluateAccess, getSecurityCatalog
- `src/main/java/com/hyrrapp/modules/support/security/dto/EvaluateAccessRequest.java`
- `src/main/java/com/hyrrapp/modules/support/security/dto/EvaluateAccessResponse.java`
- `src/main/java/com/hyrrapp/modules/support/security/dto/RecordSecurityViolationRequest.java`
- `src/main/java/com/hyrrapp/modules/support/security/dto/SecurityAuditEventDto.java`
- `src/main/java/com/hyrrapp/modules/support/security/dto/SecurityFindingDto.java`
- `src/main/java/com/hyrrapp/modules/support/security/dto/SecurityPostureSummaryDto.java`
- `src/main/java/com/hyrrapp/modules/support/security/dto/VerifyFindingRequest.java`
- `src/main/java/com/hyrrapp/modules/support/security/entity/SupportSecurityAuditEventEntity.java`
- `src/main/java/com/hyrrapp/modules/support/security/entity/SupportSecurityFindingEntity.java`
- `src/main/java/com/hyrrapp/modules/support/security/repository/SupportSecurityAuditEventRepository.java`
- `src/main/java/com/hyrrapp/modules/support/security/repository/SupportSecurityFindingRepository.java`
- `src/main/java/com/hyrrapp/modules/support/security/service/SupportSecurityHardeningService.java`
- `src/main/java/com/hyrrapp/modules/support/security/service/impl/SupportSecurityHardeningServiceImpl.java`
  - Constants: CATALOG_RESOURCE = "classpath:architecture/support-security-audit-authorization-hardening-catalog.json"
  - Methods: init, getSecurityPostureSummary, listSecurityFindings, getSecurityFinding, verifyFinding, listSecurityAuditEvents, evaluateAccess, recordSecurityViolation
