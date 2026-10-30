# Module 34 — Tenant Isolation & Security Report

## 1. Multi-Tenant Isolation
- **Data Partitioning:** Every background job and notification delivery record carries a mandatory `tenantId` (or `"SYSTEM"` for cross-tenant infrastructure maintenance jobs).
- **Query Scoping:** Repository methods enforce tenant boundaries (`findByTenantIdAndStatusOrderByCreatedAtDesc`).
- **REST Endpoints:** The operational controller checks user tenancy and role authorization before allowing queries or management actions on jobs or notification deliveries.

## 2. Access Control & Authorization Matrix
Endpoints exposed under `/api/v1/recruitment/jobs` enforce Spring Security `@PreAuthorize`:

| Endpoint | Permitted Roles | Purpose |
|---|---|---|
| `GET /api/v1/recruitment/jobs` | RECRUITER, HIRING_MANAGER, COMPANY_ADMIN, ADMIN, SUPER_ADMIN | List jobs |
| `GET /api/v1/recruitment/jobs/dead-letter` | COMPANY_ADMIN, ADMIN, SUPER_ADMIN | List failed jobs |
| `POST /api/v1/recruitment/jobs/{jobId}/retry` | COMPANY_ADMIN, ADMIN, SUPER_ADMIN | Manual retry |
| `POST /api/v1/recruitment/jobs/{jobId}/cancel` | COMPANY_ADMIN, ADMIN, SUPER_ADMIN | Cancel work |
| `GET /api/v1/recruitment/jobs/metrics` | COMPANY_ADMIN, ADMIN, SUPER_ADMIN | Live health |
| `GET /api/v1/recruitment/jobs/deliveries` | RECRUITER, HIRING_MANAGER, COMPANY_ADMIN, ADMIN, SUPER_ADMIN | View notifications |

## 3. Data Sanitization & PII Protection
- Error messages written to `failureReason` are trimmed and sanitized to prevent PII or database credentials from leaking into log stores or admin dashboards.
- Email contents and metadata in `payload` adhere to GDPR and data protection classifications established in Module 33.

