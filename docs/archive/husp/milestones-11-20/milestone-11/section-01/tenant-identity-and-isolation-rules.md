# MODULE 11: TENANT IDENTITY AND ISOLATION RULES

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 11 — Multi-Tenant Search Index Design and Lifecycle Management  
**Date**: November 2026  

---

## 1. Executive Summary

This standard formalizes the rules governing tenant identity extraction, boundary enforcement, document scoping, and cross-tenant leakage prevention in HUSP.

---

## 2. Trusted Server-Side Tenant Extraction

To eliminate tenant spoofing and elevation-of-privilege attacks:
1. **Zero Client Trust**: Client-supplied headers (e.g. `X-Tenant-Id`), query parameters (`?companyId=...`), or body fields are **never** trusted as proof of authorization.
2. **Cryptographic Grounding**: The calling user's tenant identity is extracted exclusively server-side from the verified Spring Security JWT access token claims:
   * `company_id`: Numeric identifier of the employer organization.
   * `authorities`: User roles (`ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN`, `ROLE_SUPERADMIN`).
3. **Format Validation**: Handled by `TenantContextValidator`:
   * `validateCompanyId(Long id)`: Requires a positive, non-null numeric integer.
   * `validateTenantString(String s)`: Enforces `^[a-zA-Z0-9_-]{1,64}$`, rejecting query wildcards (`*`, `?`) and path traversals (`../`).

---

## 3. Document Tenant Scoping Rules

Every search document envelope processed by HUSP must adhere to the index family's tenancy contract:

* **Tenant-Scoped Families (`JOB`, `DOCUMENT`)**:
  * Must possess a non-null, positive `companyId`.
  * Envelopes missing `companyId` are rejected by `TenantContextValidator.validateDocumentTenantScoping(family, envelope)`.
* **Global / Independent Families (`CANDIDATE`, `COMPANY`)**:
  * For `COMPANY`: `companyId` is self-referential (`companyId = sourceId`).
  * For `CANDIDATE`: `companyId` is null (independent candidate profile) unless attached to a specific employer requisition.

---

## 4. Cross-Tenant Boundary Enforcement

When an authenticated recruiter or company administrator interacts with tenant-scoped documents or queries:

```java
tenantValidator.enforceTenantBoundary(authenticatedCompanyId, targetCompanyId);
```

* If `authenticatedCompanyId != targetCompanyId`:
  * A `java.lang.SecurityException` is thrown immediately.
  * A security audit event is logged with correlation IDs.
  * Operation halts before reaching OpenSearch.
* **Super-Admin Exception**: Super-administrators (`ROLE_SUPERADMIN`) possess authorized cross-tenant inspection rights.

