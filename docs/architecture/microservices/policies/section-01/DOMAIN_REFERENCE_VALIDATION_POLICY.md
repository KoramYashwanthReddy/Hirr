# Domain Reference Validation Policy

## Standardized Architectural Policy for Cross-Domain Scalar Identifier Handling

**Platform:** HirrApp Enterprise Talent Platform  
**Phase:** D — Data Ownership & Reliable Event Infrastructure  
**Module:** 16 of 50 — Scalar IDs & Domain Reference Refactor  
**Status:** Baseline Final  

---

## 1. Core Principles

1. **Scalar Primitive Identifiers:** Cross-domain references must use `Long` or `UUID` primitive scalar types (`userId`, `companyId`, `jobId`).
2. **Zero In-Memory Entity Navigation:** Code must not execute object traversals such as `application.getJobPosting().getCompany().getOwner()`. Each domain must resolve references using its local data or explicit internal API calls.
3. **Zero Cross-Domain Cascades:** No JPA entity may declare `CascadeType.ALL`, `CascadeType.REMOVE`, or `orphanRemoval = true` pointing to an entity in another domain.
4. **Zero Cross-Domain Entity Mutations:** A service in Domain A must never modify an entity belonging to Domain B via local entity managers.
5. **Strict Tenant and Identity Validation:** Ingress requests bearing scalar IDs (`companyId`, `jobId`) must always be validated against the authenticated user's permissions and company context (`CompanyMemberRepository.existsByCompanyIdAndUserId`).
