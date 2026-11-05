# Module 32: Security & Tenant Isolation Architecture

## 1. Authentication & Role-Based Access Control (RBAC)

All endpoints under `/api/v1/recommendations/governance` are protected by Spring Security and JWT authentication. Access is strictly scoped to authorized administrative and recruiter roles:

| Endpoint Pattern | Allowed Roles | Description |
| :--- | :--- | :--- |
| `GET /governance/metrics` | `ADMIN`, `SUPER_ADMIN`, `COMPANY_ADMIN`, `RECRUITER` | Quality metrics scoped to tenant or platform |
| `POST /governance/evaluations/run` | `ADMIN`, `SUPER_ADMIN` | Privileged evaluation execution |
| `GET /governance/evaluations/**` | `ADMIN`, `SUPER_ADMIN`, `COMPANY_ADMIN` | Evaluation run inspection |
| `GET /governance/findings/**` | `ADMIN`, `SUPER_ADMIN`, `COMPANY_ADMIN` | Finding inspection |
| `PUT /governance/findings/{id}/review` | `ADMIN`, `SUPER_ADMIN` | Finding lifecycle state transition |
| `POST /governance/fairness/assess` | `ADMIN`, `SUPER_ADMIN` | Disparity assessment trigger |
| `GET /governance/fairness/**` | `ADMIN`, `SUPER_ADMIN`, `COMPANY_ADMIN` | Disparity results inspection |
| `GET /governance/audit` | `ADMIN`, `SUPER_ADMIN` | Governance audit log access |
| `GET /governance/explanations/inspect` | `ADMIN`, `SUPER_ADMIN`, `COMPANY_ADMIN`, `RECRUITER` | Evidence traceability inspection |

---

## 2. Multi-Tenant Scoping & Isolation

HirrApp serves both platform administrators and company tenants. Module 32 enforces strict tenant isolation:

```mermaid
flowchart TD
    Req["Incoming HTTP Request"] --> Auth["JWT Authentication Filter"]
    Auth --> RoleCheck{"Has Required Role?"}
    RoleCheck -->|No| 403["403 Forbidden"]
    RoleCheck -->|Yes| TenantScope{"User Type?"}
    TenantScope -->|SUPER_ADMIN / ADMIN| Global["Access Global Platform Metrics<br/>OR Filter by Specific companyId"]
    TenantScope -->|COMPANY_ADMIN / RECRUITER| Enforced["Strict Scope:<br/>WHERE company_id = principal.companyId"]
    Enforced --> Query["Isolated Database Query"]
    Global --> Query
```

### Tenancy Rules
1. **No Cross-Tenant Visibility**: A company admin or recruiter can never view another company's evaluation runs, findings, or feedback.
2. **Untrusted Client Tenant IDs**: Client-supplied `companyId` query parameters from non-superadmin actors are ignored or validated against `principal.getCompanyId()`.
3. **Insecure Direct Object Reference (IDOR) Protection**: Finding IDs (`FINDING-XXXXXXXX`) and Evaluation IDs (`EVAL-XXXXXXXX`) use non-sequential UUID tokens to prevent enumeration attacks.
4. **Audit Data Leak Prevention**: Audit log entries for tenant-specific actions are partitioned by `tenantId`.

---

## 3. Input Validation & Defense in Depth

1. **Category Validation**: Validated against server-side enums (`FindingReviewStatus`, `FindingSeverity`, `OperationalGroupDimension`).
2. **Comment Length Bounds**: Finding review notes and remediation text are constrained to 2000 and 1000 characters respectively.
3. **No Sensitive Leakage in Errors**: Exceptions map to standardized `ApiResponse.error()` payloads without leaking stack traces or credentials.

