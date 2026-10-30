# Module 33 — Audit Integrity and Access Control

## 1. Tamper Resistance and Verification Engine

Recruitment audit records are cryptographically linked using SHA-256 digests. The integrity engine evaluates tenant ledgers to detect:
- Altered column values (e.g., modified actor email, changed timestamp, manipulated outcome).
- Inserted fraudulent records out of order.
- Deleted audit log rows (broken sequence links).

---

## 2. Verification Algorithm (`verifyAuditChainIntegrity`)

```mermaid
flowchart LR
    G["Genesis (GENESIS)"] --> E1["Event 1 Hash (H1)"]
    E1 --> E2["Event 2 Hash (H2)"]
    E2 --> E3["Event 3 Hash (H3)"]
    E3 --> Head["Head Hash"]
```

When `GET /api/v1/recruitment/governance/audit/integrity` is invoked:
1. All records for the tenant are fetched ordered by `id ASC`.
2. The initial record must have `previous_hash = "GENESIS"`.
3. Every subsequent record $i$ must have:
   - `log[i].previous_hash == log[i-1].integrity_hash`
   - `log[i].integrity_hash == SHA256(canonicalPayload(log[i]))`
4. If any condition fails, `AuditIntegrityReportDto` returns `valid = false`, counts the broken links, and enumerates the specific `corruptedEventRefs`.

---

## 3. Strict Access Control & Authorization Matrix

Audit ledgers and compliance governance endpoints are strictly protected by Spring Security RBAC:

| Endpoint | Roles Allowed | Security Rationale |
|---|---|---|
| `GET /api/v1/recruitment/governance/audit/logs` | `RECRUITER`, `HIRING_MANAGER`, `ADMIN`, `SUPER_ADMIN` | Recruiter operational auditing within tenant boundaries. |
| `GET /api/v1/recruitment/governance/audit/resource/**` | `RECRUITER`, `HIRING_MANAGER`, `ADMIN`, `SUPER_ADMIN` | Detailed timeline audit for specific candidates or offers. |
| `GET /api/v1/recruitment/governance/audit/integrity` | `COMPANY_ADMIN`, `COMPANY_OWNER`, `ADMIN`, `SUPER_ADMIN` | Compliance audit verification; restricted to governance owners. |
| `POST /api/v1/recruitment/governance/legal-holds` | `COMPANY_ADMIN`, `ADMIN`, `SUPER_ADMIN` | Legal counsel & executive action. |
| `DELETE /api/v1/recruitment/governance/legal-holds/**` | `COMPANY_ADMIN`, `ADMIN`, `SUPER_ADMIN` | Legal counsel release. |
| `POST /api/v1/recruitment/governance/retention/execute` | `ADMIN`, `SUPER_ADMIN` | Administrative retention trigger. |
| `POST /api/candidate/privacy/requests` | `isAuthenticated()` (`ROLE_USER` / Candidate) | Self-service candidate GDPR/CCPA request submission. |
| `GET /api/candidate/privacy/export` | `isAuthenticated()` (`ROLE_USER` / Candidate) | Candidate personal data download. |

