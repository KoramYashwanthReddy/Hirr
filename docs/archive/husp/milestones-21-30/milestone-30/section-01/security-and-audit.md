# Module 30 — Security Controls, Role Authorization, and Audit Logging

## 1. Executive Summary
This document specifies the authentication controls, authorization checks, role requirements, and audit logging standards governing HUSP search ranking configuration and feature management.

## 2. Authentication and Role-Based Access Control (RBAC)

All ranking administration endpoints are exposed under `/api/v1/search/admin/ranking/**`.

### 2.1 Defense-in-Depth Authorization Architecture
Access is secured through a two-tier defense-in-depth enforcement model:
1. **HTTP Security Filter Level (`SearchSecurityConfiguration`)**:
   ```java
   .requestMatchers("/api/v1/search/admin/**").hasAnyRole("ADMIN", "SUPERADMIN", "SUPER_ADMIN")
   ```
   Requests lacking the required authorities are rejected at the security filter layer before reaching controller dispatch.
2. **Method-Level Security (`@PreAuthorize`)**:
   ```java
   @PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN')")
   ```
   Ensures method invocation is guarded against internal proxy or bypass attacks.

### 2.2 Access Control Matrix

| Endpoint | Method | Permitted Roles | Unauthorized Status |
|---|---|---|---|
| `/api/v1/search/admin/ranking/config` | `GET` | `ADMIN`, `SUPERADMIN`, `SUPER_ADMIN` | `401 Unauthorized` / `403 Forbidden` |
| `/api/v1/search/admin/ranking/config` | `PUT` | `ADMIN`, `SUPERADMIN`, `SUPER_ADMIN` | `401 Unauthorized` / `403 Forbidden` |
| `/api/v1/search/admin/ranking/feature-flags` | `GET` | `ADMIN`, `SUPERADMIN`, `SUPER_ADMIN` | `401 Unauthorized` / `403 Forbidden` |
| `/api/v1/search/admin/ranking/feature-flags/{flagKey}` | `PUT` | `ADMIN`, `SUPERADMIN`, `SUPER_ADMIN` | `401 Unauthorized` / `403 Forbidden` |
| `/api/v1/search/admin/ranking/reset` | `POST` | `ADMIN`, `SUPERADMIN`, `SUPER_ADMIN` | `401 Unauthorized` / `403 Forbidden` |
| `/api/v1/search/admin/ranking/audit-log` | `GET` | `ADMIN`, `SUPERADMIN`, `SUPER_ADMIN` | `401 Unauthorized` / `403 Forbidden` |

Recruiters (`ROLE_RECRUITER`), company owners (`ROLE_COMPANY_OWNER`), candidates (`ROLE_CANDIDATE`), and anonymous callers are strictly prohibited from viewing or altering ranking configuration.

## 3. Safe Audit Logging Standard

Every ranking mutation (full update, flag toggle, reset, or rejected attempt) is logged via `SearchRankingAuditService`.

### 3.1 Audit Record Data Model (`SearchRankingAuditRecord`)
- `auditId`: UUID string uniquely identifying the audit event.
- `timestamp`: UTC `Instant` of the event.
- `actor`: Resolved username or email of the authenticated principal (e.g. `"admin@hyrrapp.com"`).
- `action`: Canonical operation code (`UPDATE_CONFIG`, `TOGGLE_FEATURE_FLAG`, `RESET_TO_DEFAULTS`).
- `targetProperty`: The property key mutated or `"ALL"` for bulk update.
- `previousValue`: String representation of prior state.
- `newValue`: String representation of new state.
- `status`: `"SUCCESS"` or `"REJECTED"`.
- `details`: Descriptive rationale or validation error message.

### 3.2 Information Privacy Guarantees
- **No PII Leaks**: The audit service records strictly administrative parameters (weights, thresholds, flags). It never records candidate resumes, names, demographic data, or document payloads.
- **No Secret Leaks**: The ranking subsystem does not contain secrets or passwords; nevertheless, error messages are sanitized before recording.
- **Bounded Retention**: To prevent unbounded memory consumption, the in-memory audit log retains a sliding window of the last 200 events via `ConcurrentLinkedDeque`. Older events are safely evicted.

