# Module 103 — Implementation Map & Governance Specification
## Support Audit Service, Sensitive Access Monitoring & Evidence Integrity
### Phase 21 — Security, Privacy & Compliance | HirrApp Ultimate Enterprise Support System

---

## 1. Scope & Frozen Roadmap Alignment
- **Module ID**: 103
- **Phase**: Phase 21 (Security, Privacy & Compliance) — Module 3 of Phase 21
- **Roadmap Position**: Module 103 of 120. Preceding verified modules: Module 101 (End-to-End Security Hardening) and Module 102 (Privacy Requests, Data Retention, Redaction & Secure Deletion).
- **Strict Scope Boundaries**: Implement Module 103 only. Do NOT implement Module 104 or later. Do not rename, renumber, merge, or reorder roadmap modules.

---

## 2. Audit Target Operations Coverage Matrix

| Sensitive Operation | Audited Component | Authoritative Event Type | Target Resource | Failure/Denial Audited | Test Verification |
|:---|:---|:---|:---|:---|:---|
| **Restricted Ticket Access** | `SupportTicketService` | `TICKET_READ_SENSITIVE` | `SUPPORT_TICKET` | YES (`DENIED`) | Unit & Node acceptance tests |
| **Protected Attachment Download** | `SupportAttachmentService` | `ATTACHMENT_DOWNLOAD` | `ATTACHMENT` | YES (`DENIED`) | Unit & Node acceptance tests |
| **Executive Export Creation/Download** | `SupportExecutiveDashboardExportService` | `EXPORT_REQUEST_CREATED` / `EXPORT_FILE_DOWNLOADED` | `EXECUTIVE_EXPORT` | YES (`FAILURE`) | Unit & Node acceptance tests |
| **Privacy Request Submission/Review** | `SupportPrivacyLifecycleService` | `PRIVACY_REQUEST_SUBMITTED` / `PRIVACY_REVIEW_DECIDED` | `PRIVACY_REQUEST` | YES (`DENIED`) | Unit & Node acceptance tests |
| **Legal Hold Creation/Release** | `SupportPrivacyLifecycleService` | `LEGAL_HOLD_CREATED` / `LEGAL_HOLD_RELEASED` | `LEGAL_HOLD` | YES (`DENIED`) | Unit & Node acceptance tests |
| **Security Finding Verification/Scan** | `SupportSecurityHardeningService` | `SECURITY_SCAN_TRIGGERED` / `SECURITY_FINDING_VERIFIED` | `SECURITY_FINDING` | YES (`DENIED`) | Unit & Node acceptance tests |
| **Audit System Access & Verification** | `SupportAuditPlatformService` | `AUDIT_SEARCH_ACCESSED` / `INTEGRITY_VERIFICATION_RUN` | `AUDIT_LOG` | YES (`DENIED`) | Unit & Node acceptance tests |
| **Suspicious Alert Lifecycle Mutation** | `SupportAuditPlatformService` | `SUSPICIOUS_ALERT_UPDATED` / `SUSPICIOUS_ALERT_RESOLVED` | `SUSPICIOUS_ALERT` | YES (`DENIED`) | Unit & Node acceptance tests |

---

## 3. Cryptographic Hash-Chaining & Tamper Detection Model

```
Genesis Record (Sequence 1):
PreviousHash = "0000000000000000000000000000000000000000000000000000000000000000"
IntegrityHash = SHA-256(canonicalPayload + "|" + PreviousHash)

Record N (Sequence N):
PreviousHash = Record_{N-1}.IntegrityHash
IntegrityHash = SHA-256(canonicalPayload + "|" + PreviousHash)

Canonical Payload String:
String.format("%s|%d|%s|%s|%s|%s|%s|%s|%s",
    chainPartitionKey,
    chainSequence,
    eventId,
    actorEmail,
    action,
    targetResourceType,
    targetResourceId,
    outcome,
    previousRecordHash)
```

- **Partitioning**: Events are partitioned by `chainPartitionKey` (e.g. `GLOBAL` or tenant scope) to ensure safe, scalable, sequence-ordered concurrency.
- **Verification Engine**: `runIntegrityVerification` checks every record in a sequence range:
  1. Compares stored `integrityHash` with computed hash.
  2. Compares record's `previousRecordHash` with the previous record's `integrityHash`.
  3. Verifies sequence continuity (`N = N-1 + 1`).
  4. Returns `VERIFIED` if pristine, or `TAMPER_DETECTED` with specific `mismatchedEventId` and details if any byte changed.

---

## 4. Database Migration Specification (`V295_17`)
- **File**: `src/main/resources/db/manual/V295_17__support_audit_sensitive_access_evidence_integrity.sql`
- **Tables**:
  1. `support_audit_platform_events`:
     - Tracks all audit events with cryptographic integrity hashes.
     - Immutable at application level (`@PreUpdate` and `@PreRemove` reject mutations).
     - Indexes: `idx_sape_event_id`, `idx_sape_category_created`, `idx_sape_actor_created`, `idx_sape_target`, `idx_sape_company_scope`, `idx_sape_chain`, `idx_sape_correlation`.
  2. `support_audit_suspicious_alerts`:
     - Tracks detected suspicious access patterns and investigation state machine.
     - Indexes: `idx_sasa_alert_id`, `idx_sasa_status`, `idx_sasa_severity`, `idx_sasa_company_scope`, `idx_sasa_actor`.
  3. `support_audit_integrity_runs`:
     - Historical record of tamper-verification execution runs.
     - Indexes: `idx_sair_run_id`, `idx_sair_partition`, `idx_sair_status`, `idx_sair_started_at`.
  4. `support_audit_detection_rules`:
     - Configurable detection rules for suspicious access monitoring.
     - Pre-seeded with 5 baseline rules (`RULE-DENIED-SPIKE`, `RULE-BULK-EXPORT`, `RULE-CROSS-TENANT`, `RULE-AUDIT-INSPECTION`, `RULE-INTEGRITY-TAMPER`).

---

## 5. API Endpoint Contract
Base Path: `/api/v1/support/audit-platform`

| Method | Endpoint | Security Annotation | Description |
|:---|:---|:---|:---|
| `POST` | `/api/v1/support/audit-platform/events` | `@PreAuthorize("@supportSecurity.canRecordAuditEvent()")` | Record a server-side verified audit event |
| `GET` | `/api/v1/support/audit-platform/events` | `@PreAuthorize("@supportSecurity.canViewAuditPlatform()")` | Paginated search of audit events with multi-criteria filters |
| `GET` | `/api/v1/support/audit-platform/events/{eventId}` | `@PreAuthorize("@supportSecurity.canViewAuditPlatform()")` | Retrieve single audit event detail & hash proof |
| `GET` | `/api/v1/support/audit-platform/sensitive-access/summary` | `@PreAuthorize("@supportSecurity.canViewAuditPlatform()")` | Summarize sensitive resource access & denial metrics |
| `GET` | `/api/v1/support/audit-platform/alerts` | `@PreAuthorize("@supportSecurity.canViewAuditPlatform()")` | List suspicious activity alerts by status, severity, scope |
| `GET` | `/api/v1/support/audit-platform/alerts/{alertId}` | `@PreAuthorize("@supportSecurity.canViewAuditPlatform()")` | Get alert details & triggering event references |
| `POST` | `/api/v1/support/audit-platform/alerts/{alertId}/status` | `@PreAuthorize("@supportSecurity.canManageSuspiciousAlerts()")` | Update alert investigation status (Auditor Guard) |
| `POST` | `/api/v1/support/audit-platform/integrity/verify` | `@PreAuthorize("@supportSecurity.canRunIntegrityVerification()")` | Trigger cryptographic hash chain verification run |
| `GET` | `/api/v1/support/audit-platform/integrity/runs` | `@PreAuthorize("@supportSecurity.canViewAuditPlatform()")` | List historical integrity verification runs |
| `GET` | `/api/v1/support/audit-platform/integrity/runs/{runId}` | `@PreAuthorize("@supportSecurity.canViewAuditPlatform()")` | Get integrity verification run details & mismatch info |
| `GET` | `/api/v1/support/audit-platform/rules` | `@PreAuthorize("@supportSecurity.canViewAuditPlatform()")` | List active suspicious activity detection rules |
| `POST` | `/api/v1/support/audit-platform/rules/{ruleId}` | `@PreAuthorize("@supportSecurity.canManageAuditRules()")` | Update detection rule threshold/window (Auditor Guard) |
| `GET` | `/api/v1/support/audit-platform/catalog` | `@PreAuthorize("isAuthenticated()")` | Retrieve audit taxonomy, integrity invariants, and rules |

---

## 6. Security Evaluator Hardening (`SupportSecurityEvaluator.java`)
- `canViewAuditPlatform()`: Super Admin, Admin, Support Admin, Support Auditor, Support Quality Auditor.
- `canRecordAuditEvent()`: Any authenticated server component / admin.
- `canManageSuspiciousAlerts()`: Super Admin, Admin, Support Admin (`!isAuditorPrincipal(principal)`).
- `canRunIntegrityVerification()`: Super Admin, Admin, Support Admin, Support Auditor, Support Quality Auditor.
- `canManageAuditRules()`: Super Admin, Admin, Support Admin (`!isAuditorPrincipal(principal)`).

