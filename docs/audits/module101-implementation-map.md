# Module 101 — Implementation Map & Governance Specification
## End-to-End Support Security Audit & Authorization Hardening
### Phase 21 — Security, Privacy & Compliance | HirrApp Ultimate Enterprise Support System

---

## 1. Scope & Frozen Roadmap Alignment
- **Module ID**: 101
- **Phase**: Phase 21 (Security, Privacy & Compliance) — Module 1 of Phase 21
- **Roadmap Position**: Module 101 of 120. Preceding phase: Phase 20 (Modules 96–100) completed and verified.
- **Strict Scope Boundaries**: Implement Module 101 only. Do NOT implement Module 102 or later. Do not rename, renumber, merge, or reorder roadmap modules.

---

## 2. Threat Model & Security Audit Scope
The security audit across the HirrApp support system encompasses 9 distinct attack surfaces:
1. **Authentication Enforcement**: Spring Security HTTP filter chain, stateless JWT verification, session termination.
2. **Role-Based Access Control (RBAC)**: Platform roles (`ROLE_SUPER_ADMIN`, `ROLE_ADMIN`) and support roles (`ROLE_SUPPORT_ADMIN`, `ROLE_SUPPORT_MANAGER`, `ROLE_SUPPORT_SPECIALIST`, `ROLE_SUPPORT_AGENT`, `ROLE_SUPPORT_AUDITOR`, `ROLE_SUPPORT_QUALITY_AUDITOR`).
3. **Multi-Tenant Isolation**: Authoritative server-side resolution of company scope, prevention of cross-tenant leakage.
4. **Anti-IDOR Object Authorization**: Independent object ownership checks on tickets, conversations, attachments, and exports.
5. **Privileged Operations & Separation of Duties**: Critical actions (configuration changes, role grants, remediation) restricted from unprivileged users and auditors.
6. **Auditor Zero-Mutation Guard**: Support Auditors enjoy comprehensive inspection visibility but have zero permission to alter system state.
7. **File, Attachment & Export Defense**: Private file storage outside web roots, SHA-256 digest computation, and OWASP CWE-1236 formula injection neutralization.
8. **Asynchronous Execution & Integration Security**: Job execution tenant scoping, SSRF protection on outbound webhooks.
9. **Sensitive Data Exposure Suppression**: Zero leakage of tokens, passwords, secrets, or internal stack traces in API responses.

---

## 3. Database Migration Specification (`V295_15`)
- Migration: `src/main/resources/db/manual/V295_15__support_security_audit_authorization_hardening.sql`
- Tables:
  1. `support_security_audit_events`:
     - Tracks security violations, access denials, cross-tenant attempts, IDOR probes, and security events.
     - Columns: `id`, `event_id`, `event_type`, `severity`, `actor_id`, `actor_role`, `target_resource`, `resource_id`, `company_scope`, `attempted_scope`, `client_ip`, `user_agent`, `status`, `remediation_action`, `details_json`, `created_at`.
     - Indexes: `idx_ssae_event_id`, `idx_ssae_event_type`, `idx_ssae_actor_id`, `idx_ssae_company_scope`, `idx_ssae_created_at`.
  2. `support_security_findings`:
     - Persists identified security findings, severity, affected components, CWE codes, status, and verification test references.
     - Columns: `id`, `finding_id`, `title`, `cwe_code`, `severity`, `status`, `affected_component`, `remediation_details`, `test_reference`, `detected_at`, `verified_at`, `verified_by`.
     - Indexes: `idx_ssf_finding_id`, `idx_ssf_severity`, `idx_ssf_status`.

---

## 4. API Endpoint Contract
Base path: `/api/v1/support/security`

| Method | Endpoint | Security Annotation | Description |
|:---|:---|:---|:---|
| `GET` | `/api/v1/support/security/posture` | `@PreAuthorize("@supportSecurity.canViewSecurityFindings()")` | Security posture score, active alerts, breakdown by severity |
| `GET` | `/api/v1/support/security/findings` | `@PreAuthorize("@supportSecurity.canViewSecurityFindings()")` | List verified security findings (SEC-01 to SEC-08) |
| `GET` | `/api/v1/support/security/findings/{findingId}` | `@PreAuthorize("@supportSecurity.canViewSecurityFindings()")` | Retrieve single finding details, CWE code, remediation |
| `POST` | `/api/v1/support/security/findings/{findingId}/verify` | `@PreAuthorize("@supportSecurity.canManageSecurityFindings()")` | Verify remediation (Auditor Zero-Mutation Guard applies) |
| `GET` | `/api/v1/support/security/events` | `@PreAuthorize("@supportSecurity.canViewSecurityAuditEvents()")` | Paginated stream of security audit events and access violations |
| `POST` | `/api/v1/support/security/evaluate-access` | `@PreAuthorize("isAuthenticated()")` | Pre-flight security & anti-IDOR evaluation for resources |
| `GET` | `/api/v1/support/security/catalog` | `@PreAuthorize("isAuthenticated()")` | Invariant catalog and CWE vulnerability mappings |

---

## 5. Security Evaluator Hardening (`SupportSecurityEvaluator.java`)
- `canViewSecurityFindings()`: SUPER_ADMIN, ADMIN, SUPPORT_ADMIN, SUPPORT_AUDITOR, SUPPORT_QUALITY_AUDITOR.
- `canManageSecurityFindings()`: SUPER_ADMIN, ADMIN, SUPPORT_ADMIN (Auditors blocked via `isAuditorPrincipal(principal)`).
- `canViewSecurityAuditEvents()`: SUPER_ADMIN, ADMIN, SUPPORT_ADMIN, SUPPORT_AUDITOR, SUPPORT_QUALITY_AUDITOR.
- `canTriggerSecurityScan()`: SUPER_ADMIN, ADMIN, SUPPORT_ADMIN (Auditor Zero-Mutation Guard).
- `canRemediateSecurityFinding()`: SUPER_ADMIN, ADMIN, SUPPORT_ADMIN (Auditor Zero-Mutation Guard).
- `validateTenantAndObjectAccess()`: Authoritative validation rejecting IDOR and cross-tenant probes with automated audit logging.
