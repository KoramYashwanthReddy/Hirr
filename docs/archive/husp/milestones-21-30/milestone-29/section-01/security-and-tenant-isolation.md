# HUSP Module 29 — Security and Tenant Isolation Report

## 1. Verified Authorization Flow

Cross-domain search processing operates strictly downstream of verified authentication and authorization:
1. **Authentication**:
   Validated via Spring Security and JWT. Client-supplied user identity or tenant identity in JSON payloads is rejected; only trusted security context claims (`effectiveTenantId`, `principal`) are authoritative.
2. **Domain Permission Verification**:
   - `JOB`, `COMPANY`: Publicly searchable across active records.
   - `CANDIDATE`: Candidate visibility flags (`publicProfile == true`, `searchable == true`) enforced; recruiter/admin role required for non-public candidates.
   - `DOCUMENT`: Strict recruiter/admin authority required with a verified server-side `effectiveTenantId`.

---

## 2. Multi-Tenant Isolation Safeguards

1. **Pre-Blending Exclusion**:
   Any document record whose `companyId` does not match the active `effectiveTenantId` is rejected at retrieval query construction, hit mapping, and domain ranking.
2. **Cross-Domain Deduplication Safeguard**:
   `CrossDomainDeduplicator` validates `companyId` metadata on tenant-scoped items. Hits bearing mismatched tenant IDs cannot be deduplicated, merged, or exposed.
3. **Diagnostics Sanitization**:
   `CrossDomainExecutionDiagnosticsDto` exposes only counts and policy names. It never records titles, document filenames, candidate names, or private tenant identifiers.

