# Module 56 — Role-Based Analytics Access and Tenant Security

## 1. Access Control Matrix

| Endpoint | Permitted Roles | Tenant Scope Enforcement | Cross-Tenant Protection |
|---|---|---|---|
| `POST /api/v1/search/analytics/event` | All authenticated users & public | Extracted from `SearchPrincipal.companyId` | Server-derived; client tenant overrides ignored |
| `POST /api/v1/search/analytics/feedback` | All authenticated users | Extracted from `SearchPrincipal.companyId` | Server-derived; client tenant overrides ignored |
| `GET /api/v1/search/analytics/summary` | `RECRUITER`, `COMPANY_ADMIN`, `ADMIN` | Strictly bounded to authenticated tenant | Throws `AccessDeniedException` on tenant mismatch |
| `GET /api/v1/search/admin/analytics/platform-summary`| `ADMIN`, `SUPERADMIN` | Platform-wide aggregation | Denied (403) to non-platform administrators |

---

## 2. Multi-Tenant Defense-in-Depth
1. **Server-Side Context Binding**:
   The client cannot pass a `tenantId` parameter in the request body to write events into another company's analytics bucket. `SearchAnalyticsService` derives `tenantId` exclusively from the authenticated JWT `SearchPrincipal`.
2. **AccessDenied on Query Mismatch**:
   In `SearchAnalyticsService.getTenantSummaryReport(...)`, if a recruiter authenticated with `companyId = 10` attempts to query `?tenantId=20`, the service throws an explicit `AccessDeniedException`:
   ```java
   if (requestedTenantId != null && !requestedTenantId.equals(authenticatedTenantId)) {
       throw new AccessDeniedException("Access denied: client cannot view analytics for another tenant.");
   }
   ```

