# Module 121 — Enterprise Tenant Isolation & Cross-Company Data Security Enforcement
## Implementation Map & Security Governance Specification

**Project:** HirrApp Ultimate Enterprise Support System  
**Phase:** 25 — Enterprise Tenant Security, Advanced Isolation & Cross-Company Governance  
**Module:** 121 — Enterprise Tenant Isolation & Cross-Company Data Security Enforcement  
**Catalog:** `src/main/resources/architecture/enterprise-tenant-isolation-cross-company-security-catalog.json`  

---

## 1. Executive Summary & Purpose

Module 121 delivers enterprise-grade tenant isolation, zero-trust cross-company data security enforcement, and anti-IDOR protection across the entire HirrApp platform. It ensures that authenticated users belonging to Company A can under no circumstances read, mutate, delete, or discover private resources belonging to Company B, unless an explicitly authorized, time-bounded, and audited cross-company delegation exists.

---

## 2. Invariant Traceability & Enforcement Matrix

| Invariant Code | Invariant Name | Architectural Specification | Enforcement Point |
|---|---|---|---|
| `INV-TEN-01` | Authoritative Backend Tenant Context | Tenant context must originate exclusively from validated authentication tokens and verified active company memberships. Never trust a client-supplied companyId. | `EnterpriseTenantIsolationServiceImpl.resolveAuthoritativeTenantContext()` |
| `INV-TEN-02` | Anti-IDOR Resource Isolation | Direct resource lookups matching another company must fail with `ResourceNotFoundException` (HTTP 404), completely preventing resource existence enumeration. | `TenantDataIsolationGuard.assertBelongsToTenant()` & `EnterpriseTenantIsolationServiceImpl` |
| `INV-TEN-03` | Complete Nested Ownership Verification | Child resources (ticket messages, notes, attachments, billing items) must have their entire parent ownership hierarchy validated before access is granted. | `EnterpriseTenantIsolationServiceImpl.validateNestedResourceAccess()` |
| `INV-TEN-04` | Ownership Immutability & Mass Assignment Guard | Resource company ownership is strictly immutable after creation. Client requests cannot modify companyId or reassign tenant ownership without explicit dual-control authorization. | Service-layer validation & DTO binding guards |
| `INV-TEN-05` | Collection & Search Zero-Leakage | All collection queries, search queries, pagination totals, and facet aggregations must include mandatory tenant filter predicates (`WHERE company_id = :tenantId`). | Repository query contracts & service layer pagination bounds |
| `INV-TEN-06` | Membership Revocation Real-Time Invalidation | Revoked or suspended company memberships must be rejected immediately at runtime. Stale JWT tokens cannot maintain access once membership is no longer `ACTIVE`. | `TenantAuthorizationServiceImpl` querying `CompanyMemberRepository` |
| `INV-TEN-07` | Controlled Cross-Company Operations | Any legitimate cross-company operation (e.g., outsourced specialist queue handling, vendor escalation) requires time-bounded, purpose-specific, audited authorization. | `tenant_cross_company_authorizations` repository & validation engine |
| `INV-TEN-08` | Immutable Cryptographic Tenant Audit Ledger | All cross-company access attempts, unauthorized probes, and privileged cross-tenant grants must be recorded into an append-only ledger with SHA-256 event chaining. | `tenant_security_audit_ledger` persistence |

---

## 3. Tenant-Owned Resources Inventory

1. **SUPPORT_TICKET**: Key entity owning customer issue records, mapped to `company_id`.
2. **TICKET_MESSAGE**: Child messages within tickets; protected through parent ticket tenant validation.
3. **SUPPORT_ATTACHMENT**: Uploaded documents, resumes, screenshots; protected through tenant-scoped presigned URLs and AV quarantine inspection.
4. **BILLING_SUPPORT_RECORD**: Subscription inquiries, refund disputes; protected by company admin role and dual-control financial authorization.
5. **COMPANY_REPORT**: Operational reports, CSAT trends; protected through mandatory tenant-bounded aggregation queries.

---

## 4. Database Schema Specification (Migration V295_35)

Tables created:
1. `tenant_security_policies`: Policies defining isolation mode, anti-IDOR masking, and cross-company rules.
2. `tenant_cross_company_authorizations`: Authorized cross-company access grants with purpose, expiry, and approvers.
3. `tenant_security_audit_ledger`: Append-only immutable audit trail with SHA-256 event chaining.
4. `tenant_resource_ownership_rules`: Resource-to-tenant mapping rules.

---

## 5. Security & Route Protection

- **Endpoint Prefix:** `/api/v1/support/tenant-security/**`
- **SecurityConfig:** Authenticated access.
- **SupportSecurityEvaluator:**
  - `canViewTenantSecurityDashboard`: SUPER_ADMIN, ADMIN, SUPPORT_ADMIN, SUPPORT_AUDITOR.
  - `canManageTenantSecurity`: SUPER_ADMIN, ADMIN.
  - `canAuthorizeCrossCompanyAccess`: SUPER_ADMIN, ADMIN.
  - `Auditor Zero-Mutation Guard`: Rejects `ROLE_SUPPORT_AUDITOR` with warning log.

