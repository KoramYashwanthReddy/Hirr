# HirrApp Unified Search Platform (HUSP) — Module 41 Platform Administration Design
## Architecture, Control Console, and Operational Governance

### 1. Executive Summary

Module 41 establishes the centralized platform administration and governance capability for the Hirr Unified Search Platform (HUSP). It delivers an administrative console and RESTful API suite enabling authorized platform administrators (`ROLE_ADMIN`, `ROLE_SUPER_ADMIN`, `ROLE_SUPERADMIN`) to inspect search cluster status, supervise managed index lifecycles, configure operational query bounds, toggle search feature flags, and review an immutable governance audit trail.

All administrative interfaces enforce strict backend authorization; company-level roles (`COMPANY_ADMIN`, `COMPANY_OWNER`, `RECRUITER`, `INTERVIEWER`) and general members are completely prevented from accessing or modifying platform governance resources.

---

### 2. Administrative Architecture Overview

```
+----------------------------------------------------------------------------------------------------+
|                                    Superadmin Administrative UI                                     |
|                               (frontend/app/superadmin/search-governance/)                          |
|                                                                                                    |
|   +--------------------------+  +--------------------------+  +--------------------------------+   |
|   | Platform Overview Card   |  | Index Lifecycle Registry |  | Policies & Query Limits Form   |   |
|   | - Cluster Engine/Health  |  | - Family, Alias, Shards  |  | - Default/Max Page Size        |   |
|   | - Managed Index Counts   |  | - State Pills, Actions   |  | - Destructive Safeguard Toggle |   |
|   +--------------------------+  +--------------------------+  +--------------------------------+   |
|                                                                                                    |
|                                 +--------------------------+                                       |
|                                 | Governance Audit Trail   |                                       |
|                                 | - Immutable Action Log   |                                       |
|                                 +--------------------------+                                       |
+----------------------------------------------+-----------------------------------------------------+
                                               | HTTP REST with JWT Bearer Token
+----------------------------------------------v-----------------------------------------------------+
|                                   hyrrapp-search-service                                           |
|                                                                                                    |
|   +--------------------------------------------------------------------------------------------+   |
|   | SearchSecurityConfiguration (/api/v1/search/admin/** -> hasAnyRole ADMIN, SUPERADMIN)     |   |
|   +----------------------------------------------+---------------------------------------------+   |
|                                                  |                                                 |
|                                                  v                                                 |
|   +--------------------------------------------------------------------------------------------+   |
|   | SearchPlatformAdminController (@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', ...')"))   |   |
|   +----------------------------------------------+---------------------------------------------+   |
|                                                  |                                                 |
|          +---------------------------------------+---------------------------------------+         |
|          |                                       |                                       |         |
|          v                                       v                                       v         |
|   +----------------------+              +----------------------+              +------------------+ |
|   | CanonicalIndexReg.   |              | OpenSearchHealthInd. |              | SearchGovernance | |
|   | - IndexFamily meta   |              | - Ping / Fallback    |              | AuditService     | |
|   | - Lifecycle states   |              | - Host URIs (masked) |              | - Immutable log  | |
|   | - Destructive guard  |              |                      |              | - Safe retention | |
|   +----------------------+              +----------------------+              +------------------+ |
+----------------------------------------------------------------------------------------------------+
```

---

### 3. Administrative REST API Contracts

All endpoints reside under `/api/v1/search/admin/governance/**` and require `ROLE_ADMIN`, `ROLE_SUPERADMIN`, or `ROLE_SUPER_ADMIN`:

| Endpoint | Method | Request Payload | Response Model | Description |
|---|---|---|---|---|
| `/overview` | `GET` | None | `ApiResponse<SearchGovernanceOverviewDto>` | High-level cluster health, engine type, index counts, operational limits. |
| `/policies` | `GET` | None | `ApiResponse<SearchGovernancePolicyDto>` | Effective, configured, and default parameters distinguishing active limits. |
| `/policies` | `PUT` | `SearchGovernanceUpdateCommand` | `ApiResponse<SearchGovernancePolicyDto>` | Validated updates to query bounds, safeguards, and feature flags. |
| `/indices` | `GET` | None | `ApiResponse<List<SearchIndexSummaryDto>>` | Canonical registry details for all 4 index families (`JOB`, `CANDIDATE`, `COMPANY`, `DOCUMENT`). |
| `/indices/provision` | `POST` | `?family={code\|ALL}` | `ApiResponse<Map<String, Object>>` | Triggers safe, idempotent index provisioning. |
| `/policies/reset` | `POST` | None | `ApiResponse<SearchGovernancePolicyDto>` | Resets governance policies and feature flags to system defaults. |
| `/audit-log` | `GET` | `?limit=50&action=...&status=...` | `ApiResponse<List<SearchGovernanceAuditRecord>>` | Filtered, immutable audit log of administrative actions. |

---

### 4. Frontend UI Integration

1. **Sidebar Navigation**:
   - Integrated into `frontend/app/superadmin/components/sidebar/sidebar.js` under the `SECURITY & MONITORING` navigation section.
   - Identified by `#nav-search-governance` routing to `/app/superadmin/search-governance/`.
2. **Page Architecture (`frontend/app/superadmin/search-governance/`)**:
   - `index.html`: Semantic markup structured into Metrics Overview, Index Lifecycle Registry Table, Governance Policies Form, Feature Flags, and Audit Trail.
   - `search-governance.css`: Responsive layout conforming to HirrApp SuperAdmin design tokens (`#0F172A`, `#2563EB`, `#10B981`, `#EF4444`).
   - `search-governance.api.js`: Reusable API client wrapping fetch calls with bearer tokens, correlation headers (`X-Correlation-Id`), and error handling.
   - `search-governance.js`: Controller managing tab state, client-side privilege verification, form submissions, single and cluster-wide index provisioning, and safe HTML escaping.
3. **Operational Transparency & Error Handling**:
   - When OpenSearch cluster integration is inactive (`enabled=false`), the UI honestly displays `LOCAL_FALLBACK` with description: *"OpenSearch cluster integration is disabled; operating via local projection engine"*.
   - Never fakes cluster connectivity or presents unsupported capabilities as active.

