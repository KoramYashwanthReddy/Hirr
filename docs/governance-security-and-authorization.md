# Module 40 — Security, RBAC & Multi-Tenant Authorization

## 1. Overview
The Governance Service (`hyrrapp-governance-service`) strictly validates and enforces multi-tenant RBAC policies across all platform administration endpoints.

---

## 2. Role Permissions Matrix

| Endpoint Pattern | Method | Permitted Roles | Notes |
|---|---|---|---|
| `/actuator/**` | `*` | `permitAll()` | Liveness/Readiness probes |
| `/api/v1/features/evaluate/**` | `GET`, `POST` | `permitAll()` | Evaluates feature context |
| `/api/v1/audit/events/**` | `GET`, `POST` | `ADMIN`, `SUPER_ADMIN`, `INTERNAL_SERVICE` | Tamper-evident ledger access |
| `/api/v1/audit/events/export` | `GET` | `ADMIN`, `SUPER_ADMIN` | CSV export with injection prevention |
| `/api/v1/admin/feature-flags/**`| `*` | `ADMIN`, `SUPER_ADMIN` | Flag lifecycle management |
| `/api/v1/admin/platform/settings`| `GET` | `ADMIN`, `SUPER_ADMIN` | Read platform config |
| `/api/v1/admin/platform/settings`| `PUT` | `SUPER_ADMIN` | Strict privilege separation |
| `/api/v1/admin/system-health/**`| `GET` | `ADMIN`, `SUPER_ADMIN` | Telemetry & memory metrics |
| `/internal/**` | `*` | `INTERNAL_SERVICE` | Authorized via `X-Internal-Service-Key` |

---

## 3. Privilege Escalation Safeguards
1. **Separation of Ordinary Admin vs Super Admin:**
   - Ordinary administrators (`ROLE_ADMIN`) can view system health, inspect audit records, and toggle feature flags.
   - Modifying global platform configuration (maintenance mode, session timeout, allowed IPs) strictly requires `ROLE_SUPER_ADMIN`. An `ADMIN` receives `403 Forbidden`.
2. **Denial for Non-Admin Roles:**
   - Candidate (`ROLE_CANDIDATE`), Recruiter (`ROLE_RECRUITER`), and Interviewer roles are rejected with `403 Forbidden` across all governance and audit paths.
3. **Internal Service Authentication:**
   - Machine-to-machine integration uses a shared secret passed via `X-Internal-Service-Key`. Missing or invalid keys result in `401 Unauthorized` or `403 Forbidden`.
