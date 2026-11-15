# Module 105 — Implementation Map & Architecture Specification
## Phase 21 — Security, Privacy & Compliance
### Security Incident Response, Access Reviews & Compliance Evidence Management

---

## 1. Executive Summary & Audit Baseline

This document specifies the operational security and compliance architecture for **Module 105: Security Incident Response, Access Reviews & Compliance Evidence Management** in HirrApp.

### 1.1 Repository Security Audit Findings
1. **Security Incidents**:
   - The repository possessed an operational outage management package (`com.hyrrapp.modules.support.incident`), but had **no formal security incident response system** for security vulnerabilities, breach signals, unauthorized access events, or credential compromises.
   - Module 105 introduces a validated security incident state machine (`NEW` through `CLOSED` and `FALSE_POSITIVE`), timeline auditing, and authorized containment/remediation action tracking.
2. **Access Reviews**:
   - Access grants were previously managed statically through role assignments without periodic recertification campaigns or separation of duties.
   - Module 105 establishes structured access review campaigns (`GLOBAL_PRIVILEGED`, `COMPANY_SCOPED`, `SUPPORT_ADMIN`, `SERVICE_IDENTITY`), enforcing self-review restrictions and verifying remediation against actual authorization state.
3. **Compliance Evidence Management**:
   - Compliance records lacked cryptographic integrity checks and structured control mappings.
   - Module 105 introduces SHA-256 evidence integrity validation, internal control mappings (`CTRL-AC-01`, `CTRL-IR-01`, etc.), review workflows, and RFC 4180 / OWASP-compliant formula injection-neutralized exports.
4. **Upstream Integration**:
   - High-impact events are emitted to Module 103's tamper-evident audit platform (`SupportAuditPlatformService`).
   - Workload credentials from Module 104 (`SupportServiceIdentityService`) are subject to automated access recertification.
   - Role permissions from Module 101 are recertified and verified.

---

## 2. Core Operational & Cryptographic Invariants

```mermaid
flowchart TD
    subgraph Incident Response
        S1[Security Signal / Ingestion] --> S2[Triage & De-duplication]
        S2 --> S3[State Machine: INVESTIGATING]
        S3 --> S4[Containment Actions: Revoke/Block]
        S4 --> S5[Remediation Verification & Closure]
    end

    subgraph Access Reviews
        A1[Campaign Initiation] --> A2[Snapshot Privileged Roles & Service Keys]
        A2 --> A3[Reviewer Decision: APPROVE/REVOKE/MODIFY]
        A3 --> A4{Self-Review?}
        A4 -- Yes --> A5[REJECT: Separation of Duties Violation]
        A4 -- No --> A6[Execute Remediation & Verify Auth State]
    end

    subgraph Evidence Management
        E1[System Evidence / Audit Reference / Upload] --> E2[Compute SHA-256 Checksum]
        E2 --> E3[Control Mapping: CTRL-AC-01, etc.]
        E3 --> E4[Integrity Verification Run]
        E4 --> E5[Authorized Export with Formula Neutralization]
    end
```

### 2.1 Security Incident State Machine Progression
- Allowed transitions:
  - `NEW` -> `TRIAGED`, `INVESTIGATING`, `FALSE_POSITIVE`
  - `TRIAGED` -> `INVESTIGATING`, `CONTAINMENT_IN_PROGRESS`, `FALSE_POSITIVE`
  - `INVESTIGATING` -> `CONTAINMENT_IN_PROGRESS`, `REMEDIATION_IN_PROGRESS`, `RESOLVED`, `FALSE_POSITIVE`
  - `CONTAINMENT_IN_PROGRESS` -> `CONTAINED`, `INVESTIGATING`
  - `CONTAINED` -> `REMEDIATION_IN_PROGRESS`, `INVESTIGATING`
  - `REMEDIATION_IN_PROGRESS` -> `RECOVERY_IN_PROGRESS`, `RESOLVED`, `INVESTIGATING`
  - `RECOVERY_IN_PROGRESS` -> `RESOLVED`, `INVESTIGATING`
  - `RESOLVED` -> `CLOSED`, `INVESTIGATING` (Reopen)
  - `FALSE_POSITIVE` -> `INVESTIGATING` (Reopen with audit reason)
  - `CLOSED` -> `INVESTIGATING` (Authorized Reopen)
- Any invalid transition (e.g. `NEW` directly to `CLOSED`) throws `IllegalStateException`.

### 2.2 Access Review Separation of Duties & Remediation Verification
- Reviewers cannot approve their own permissions (`INV-SEC-OPS-03`). Attempting to do so throws `SecurityException`.
- When an access revocation is decided, the remediation action must check with the authorization subsystem. Only after the revocation is confirmed does remediation status transition to `EXECUTED` (`INV-SEC-OPS-04`).

### 2.3 Evidence Integrity & Export Safeguards
- SHA-256 checksums are calculated upon ingestion and recomputed upon verification.
- Exports format: RFC 4180 CSV compliant.
- OWASP Formula Injection Neutralization: Any field beginning with `=`, `+`, `-`, `@`, `\t`, `\r` is escaped with a leading single quote (`'`).

---

## 3. Database Schema Migration (`V295_19`)

Tables implemented:
1. `support_security_incidents`
2. `support_security_incident_events`
3. `support_security_incident_notes`
4. `support_security_incident_actions`
5. `support_security_access_review_campaigns`
6. `support_security_access_review_items`
7. `support_security_compliance_evidence`

---

## 4. REST API Endpoints Contract (`/api/v1/support/security-operations`)

| Method | Endpoint | Description | Role Required |
| :--- | :--- | :--- | :--- |
| `GET` | `/catalog` | Architecture catalog & invariants | Authenticated |
| `GET` | `/incidents` | List security incidents (filtered/paginated) | Support Admin, Auditor (Read-Only) |
| `POST` | `/incidents` | Report/create security incident | Support Admin (Auditor Blocked) |
| `GET` | `/incidents/{ref}` | Get incident details & timeline | Support Admin, Auditor (Read-Only) |
| `POST` | `/incidents/{ref}/transition` | Transition status with reason | Support Admin (Auditor Blocked) |
| `POST` | `/incidents/{ref}/notes` | Add investigation note | Support Admin (Auditor Blocked) |
| `POST` | `/incidents/{ref}/actions` | Record containment/remediation action | Support Admin (Auditor Blocked) |
| `GET` | `/access-reviews/campaigns` | List review campaigns | Support Admin, Auditor (Read-Only) |
| `POST` | `/access-reviews/campaigns` | Create review campaign | Support Admin (Auditor Blocked) |
| `GET` | `/access-reviews/campaigns/{id}/items` | List campaign items | Support Admin, Auditor (Read-Only) |
| `POST` | `/access-reviews/items/{itemId}/decision`| Submit review decision | Reviewer / Admin (Self-Review Blocked) |
| `GET` | `/evidence` | List compliance evidence | Support Admin, Auditor (Read-Only) |
| `POST` | `/evidence` | Register compliance evidence | Support Admin (Auditor Blocked) |
| `POST` | `/evidence/{id}/verify` | Execute integrity verification | Support Admin, Auditor |
| `GET` | `/evidence/export` | Download audit export (CSV) | Support Admin (Tenant-Scoped) |

---

## 5. Security & Invariant Verification Matrix

| Invariant | Protection Mechanism | Verification Test |
| :--- | :--- | :--- |
| **INV-SEC-OPS-01** | Validated state machine progression | Negative test checking rejection of `NEW` -> `CLOSED` |
| **INV-SEC-OPS-02** | Rationale required for false positives | Test verifying failure if reason missing on `FALSE_POSITIVE` |
| **INV-SEC-OPS-03** | Separation of duties in Access Reviews | Negative test verifying rejection when reviewer == subject |
| **INV-SEC-OPS-04** | Remediation verification against auth state | Verification test ensuring `EXECUTED` requires actual revocation |
| **INV-SEC-OPS-05** | SHA-256 evidence integrity check | Test asserting checksum calculation and tampering detection |
| **INV-SEC-OPS-06** | Auditor Zero-Mutation Guard | Negative test: `ROLE_SUPPORT_AUDITOR` gets 403 on transitions |
| **INV-SEC-OPS-07** | OWASP formula injection neutralization | Asserting leading single quote on formula characters in CSV |
| **INV-SEC-OPS-08** | Cross-tenant boundary isolation | Tenant scope assertions on incidents, reviews, and exports |

---

## 6. Residual Risk Assessment
- **Automated Revocation**: For mission-critical infrastructure identities, manual confirmation workflows are supported to prevent automated service interruption during business hours.
- **Evidence Storage**: Production deployments should back evidence files with AWS S3, Google Cloud Storage, or Azure Blob Storage with retention policies (WORM storage).

