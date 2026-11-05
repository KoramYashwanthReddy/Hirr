# Module 57 — Tenant Configuration Isolation

## 1. Platform-Managed Global Scope
In accordance with Module 57 Section 3 Rules 14 & 15:
- **Search Configuration is Strictly Platform-Managed**:
  Core search behavior settings (pagination limits, scoring weights, bulkhead permits, feature flags) apply uniformly across the enterprise platform to ensure deterministic search quality.
- **Tenant Isolation Invariant**:
  Individual company tenants (e.g. Acme Corp, Globex) **cannot** define private ranking weights or override global search capacity limits. Allowing arbitrary per-tenant ranking overrides would introduce unvalidated score drift and unpredictable query latency across shared OpenSearch clusters.

---

## 2. Multi-Tenant Access Rejection
- All endpoints in `SearchConfigurationGovernanceAdminController` enforce `@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN')")`.
- Any recruiter, company admin, or interviewer attempting to invoke `/api/v1/search/admin/configuration/**` receives an HTTP 403 Forbidden response.
- Client-supplied tenant IDs (`X-Tenant-Id` or request body params) are ignored; tenant identity in search queries is derived strictly from server-side JWT authentication context (`SearchPrincipal.getCompanyId()`).

