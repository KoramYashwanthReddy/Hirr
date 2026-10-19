# Module 29 — Audit, Compliance & Security Governance

## 1. Executive Summary & Architecture

Module 29 establishes enterprise-grade governance, auditability, cryptographic tamper resistance, automated security event surveillance, policy compliance lifecycle, and verifiable evidence export across HirrApp's Enterprise Integration Platform.

It integrates seamlessly with:
- **Module 23 & 26**: Incident & alerting framework (`IntegrationAlertIncidentRepository`), transforming high-risk governance violations into managed security incidents with fingerprint deduplication.
- **Module 25**: Activity exploration (`IntegrationActivityExplorerService`), providing deeper cryptographic and immutable verification over operational logs.
- **Modules 27 & 28**: Configuration and change governance, capturing immutable audit traces of approvals, activations, and rollbacks.

```
+----------------------------------------------------------------------------------------------------+
|                                    Cryptographic Audit Hash Chain                                  |
|                                                                                                    |
|  [ Genesis Node (seq=1) ]                                                                          |
|      prevHash: 0000...0000 ────────┐                                                               |
|      recordHash: HASH_1            ▼                                                               |
|                              [ Node (seq=2) ]                                                      |
|                                  prevHash: HASH_1 ──────────┐                                      |
|                                  recordHash: HASH_2         ▼                                      |
|                                                       [ Node (seq=3) ]                             |
|                                                           prevHash: HASH_2                         |
|                                                           recordHash: HASH_3                       |
|                                                                                                    |
|  Integrity Verification Engine:                                                                    |
|    - Computes SHA-256(seq | prevHash | eventType | severity | actor | company | summary | time)    |
|    - Flags TAMPERED on content alteration; flags BROKEN_CHAIN on sequence gaps or link mismatches  |
+----------------------------------------------------------------------------------------------------+
```

---

## 2. Core Capabilities

### 2.1 Append-Only Audit Trail with Cryptographic Hash Chaining
- Immutable audit records (`integration_governance_audit_logs`) tracking sequence number, previous hash, current record hash, actor email/ID, tenant company ID, resource type, sanitized action summary, outcome (`SUCCESS`, `FAILURE`, `DENIED`), and timestamp.
- SHA-256 canonical digest algorithm ensures that any alteration of persisted content or sequence is immediately detected during validation.
- Genesis previous hash: `0000000000000000000000000000000000000000000000000000000000000000`.

### 2.2 Audit Integrity Verification Service
- `IntegrationAuditIntegrityService` iterates sequentially through the chain for a given scope and company context.
- Detects:
  - Sequence gaps (missing records).
  - Predecessor linkage mismatches.
  - Cryptographic content tampering.
- Emits results into `integration_integrity_verification_runs` and triggers automated security alerts if tampering is detected.

### 2.3 Security Event Surveillance & Incident Integration
- `IntegrationSecurityEventMonitoringService` monitors governance-level events:
  - Repeated unauthorized cross-tenant access attempts.
  - Suspicious credential and vault rotation activity.
  - Cryptographic chain tampering or sequence gaps.
- Deduplicates active incidents via deterministic fingerprints (`gov:sec:{eventType}:{companyId}`) in `integration_alert_incidents`, avoiding alert storms while maintaining accurate occurrence tallies.

### 2.4 Compliance Policy Management
- Formal schema validation for compliance policies across:
  - `AUDIT_RETENTION`: Enforces retention windows between 30 and 2,555 days (7 years).
  - `SENSITIVE_DATA_REDACTION`: Secret masking directives.
  - `EXPORT_AUTHORIZATION`: Restricts sensitive file exports to authorized roles.
  - `INTEGRITY_VERIFICATION`: Automated periodic verification schedules.
  - `PRIVILEGED_ACCESS`: Super-admin escalation auditing.
  - `CHANGE_APPROVAL_ENFORCEMENT`: Four-eyes approval gating.
- Fail-closed design: unconfigured or missing policies fall back to the most conservative security baseline.
- Full versioning (`version` increment, `SUPERSEDED` previous status).

### 2.5 Data Retention & Legal Hold Protection
- Configurable retention periods with dry-run simulation mode (`IntegrationRetentionExecution`).
- **Legal Hold**: Records marked with `legalHold = true` are permanently immunized against automated expiration or batch purging, preserving evidence for ongoing litigation or compliance investigations.

### 2.6 Auditor Evidence Pack & Formula Injection Defense
- Export in CSV and JSON formats.
- **Spreadsheet Formula Injection Defense**: Any cell starting with `=, +, -, @, \t, \r` is safely prefixed with a single quote `'` and double-quoted to prevent code execution when opened in Excel or Google Sheets.
- Automatic secret redaction across all export fields via `IntegrationLogSanitizer`.
- Every export is auditable, logging initiation, row count, and business justification.

---

## 3. Database Schema

All database modifications were added to `src/main/resources/schema.sql` adhering to PostgreSQL standards:

1. `integration_governance_audit_logs`:
   - `id BIGSERIAL PRIMARY KEY`
   - `sequence_number BIGINT NOT NULL`
   - `previous_hash VARCHAR(64) NOT NULL`
   - `record_hash VARCHAR(64) NOT NULL`
   - `event_type VARCHAR(60) NOT NULL`
   - `severity VARCHAR(20) NOT NULL`
   - `actor_user_id BIGINT`
   - `actor_email VARCHAR(150)`
   - `actor_role VARCHAR(50)`
   - `company_id BIGINT`
   - `scope VARCHAR(30) NOT NULL DEFAULT 'PLATFORM'`
   - `resource_type VARCHAR(60) NOT NULL`
   - `resource_id VARCHAR(100)`
   - `correlation_id VARCHAR(100)`
   - `client_ip VARCHAR(50)`
   - `action_summary VARCHAR(1000) NOT NULL`
   - `details_json TEXT`
   - `outcome VARCHAR(20) NOT NULL DEFAULT 'SUCCESS'`
   - `justification VARCHAR(1000)`
   - `is_immutable BOOLEAN NOT NULL DEFAULT TRUE`
   - `legal_hold BOOLEAN NOT NULL DEFAULT FALSE`
   - `created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP`
2. `integration_compliance_policies`:
   - Policy records with JSON rules and version tracking.
3. `integration_retention_executions`:
   - Bounded execution runs with dry-run flag, cutoff date, eligible vs. Processed counts, duration.
4. `integration_integrity_verification_runs`:
   - Cryptographic verification runs with status (`VERIFIED`, `TAMPERED`, `BROKEN_CHAIN`, `NO_RECORDS`).

---

## 4. REST API Reference

All routes are mounted at `/api/v1/integrations/governance` and secured with `@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")`:

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/summary` | Retrieve KPI metrics (total audits, security events, active policies, legal hold count, integrity status) |
| `GET` | `/audit-logs` | Search and paginate audit logs with multi-field filtering |
| `GET` | `/audit-logs/{id}` | Inspect full audit record details with sanitized payloads |
| `POST` | `/audit-logs/{id}/legal-hold` | Apply or release legal hold on an audit record |
| `POST` | `/integrity/verify` | Trigger on-demand cryptographic chain verification |
| `GET` | `/integrity/history` | List historical chain verification runs |
| `GET` | `/security-events` | Retrieve active security surveillance alerts and incidents |
| `GET` | `/policies` | List active and archived compliance policies |
| `GET` | `/policies/{id}` | Retrieve specific policy definition |
| `POST` | `/policies` | Create and activate a new compliance policy version |
| `PUT` | `/policies/{id}` | Update policy rules or description |
| `POST` | `/policies/{id}/activate` | Activate a specific compliance policy |
| `GET` | `/retention/preview` | Preview candidate records eligible for retention purge |
| `POST` | `/retention/execute` | Execute dry-run or real batch retention job |
| `GET` | `/retention/history` | List retention job execution history |
| `POST` | `/reports/export` | Generate signed evidence export (CSV or JSON) |

---

## 5. Frontend Governance Center

Located at `src/main/resources/static/app/integrations/governance/`:
- **`index.html`**: Tabbed interface featuring Overview KPIs, Audit Trail & Hash Chain Explorer, Cryptographic Verification Console, Security Surveillance Incidents, Policy Catalog, Retention Lifecycle, and Evidence Export Center.
- **`style.css`**: Professional dark mode styling matching HirrApp's design system with responsive metrics grids and alert pills.
- **`script.js`**: Native JS API integration for live backend queries, modal inspectors, download triggers, and verification actions.
- Cross-linked in top navigation of `/app/integrations/`, `/app/integrations/environments/`, `/app/integrations/alerts/`, and `/app/integrations/logs/`.
