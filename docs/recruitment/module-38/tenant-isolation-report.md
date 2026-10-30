# Multi-Tenant Isolation & Partitioning Report

## 1. Multi-Tenancy Architecture
HirrApp implements a pooled multi-tenancy model with logical row-level isolation anchored by a mandatory `company_id` foreign key across all recruitment domain entities.

---

## 2. Tenant Context Propagation
1. Incoming HTTP request reaches `TenantContextFilter`.
2. The user's authenticated token is inspected to extract the authoritative `companyId`.
3. If an `X-Company-ID` header is present:
   - For regular users (`RECRUITER`, `COMPANY_ADMIN`), the header **must match** the token's `companyId`. If mismatched, the request is immediately rejected (`HTTP 403`).
   - For `SUPER_ADMIN`, tenant switching is permitted subject to audit logging.
4. The verified tenant ID is bound to `TenantContext` using a thread-local storage mechanism.
5. In a `finally` block, `TenantContext.clear()` is called to prevent thread-pool leakage in pooled servlet containers.

---

## 3. Database Isolation Guarantees

### 3.1 Repository Queries
All JPA repository queries and custom SQL operations include tenant qualification:
```sql
SELECT r FROM JobRequisition r WHERE r.companyId = :tenantId AND r.status = :status
```
Spring Data JPA specifications automatically append `root.get("companyId").in(tenantId)` predicates.

### 3.2 Write-Path Protection
On entity creation (`persist`), `BaseTenantEntity.prePersist()` automatically binds the active `TenantContext.getTenantId()`. Attempts by API clients to specify a foreign `companyId` in JSON request payloads are silently overridden or rejected by validation.

---

## 4. Empirical Security Test Verification

In `RecruitmentSecurityAndTenantIsolationVerificationTest`:
- `testCrossTenantRequisitionAccessBlocked`: Confirmed Company B recruiter cannot read Company A requisitions (`HTTP 403`).
- `testCrossTenantApplicationAccessBlocked`: Confirmed Company B recruiter cannot read Company A candidate applications (`HTTP 403`).
- `testTenantContextSpoofingBlocked`: Confirmed passing a spoofed `X-Company-ID` header matching Company A while authenticated as Company B fails (`HTTP 403`).\n