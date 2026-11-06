# HirrApp Enterprise Resume Intelligence & Profile Enrichment
## Security and Authorization Assessment — Module 01

**Document ID:** SEC-AUTH-ASSESS-001  
**Status:** VERIFIED COMPLIANT  
**Date:** 2026-11-05  

---

### 1. Administrative Access Control & RBAC Enforcement

The Module 01 Readiness API and Dashboard endpoints (`/api/v1/admin/resume-intelligence/**` and `/api/admin/resume-intelligence/**`) are strictly guarded by:
1. **Spring Security Filter Chain:** Configured with `JwtAuthenticationFilter`, rejecting all unauthenticated requests with HTTP 401.
2. **Method-Level Security:** Enforced via `@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")` on `ResumeIntelligenceAdminController`. Non-admin users attempting to access endpoints receive HTTP 403 Forbidden.
3. **Gateway Route Protection:** Authoritative route registry (`GatewayRouteRegistry.java`) binds `/api/v1/admin/resume-intelligence/**` exclusively to `ADMIN` and `SUPER_ADMIN` roles.

---

### 2. Document Parsing Security Boundaries (Modules 02 & 03)

1. **XXE (XML External Entity) Vulnerability Mitigation:**
   * DOCX documents are compressed OpenXML packages (`PK` magic byte).
   * Future extraction in Module 03 must configure secure XML processing (`XMLConstants.FEATURE_SECURE_PROCESSING = true`, disabling external DTDs and stylesheet compilation) to block SSRF and local file disclosures.
2. **Decompression Zip-Bomb & Memory Exhaustion Protection:**
   * File uploads are capped at 10MB (`MAX_FILE_SIZE_BYTES = 10L * 1024L * 1024L`).
   * Stream extraction limits must enforce a 10MB memory circuit-breaker and a 5-second per-document timeout.
3. **Malware Containment:**
   * Quarantined documents (`INFECTED`, `QUARANTINED`) in `user_documents` are immediately blocked from downloading or parsing.

---

### 3. PII & Candidate Data Protection

1. **Information Masking:**
   * Diagnostics endpoints report operational metrics (heap usage, connection latency, bean counts) without exposing database credentials, JWT signing keys, SMTP credentials, or candidate PII.
2. **Data Provenance & Staging Separation:**
   * Extracted contact information and employment records remain in intermediate staging (`candidate_resume_extractions`) until explicit candidate confirmation, preventing unintended profile overwrites.
3. **Secure Content Security Policy:**
   * Standard CSP headers (`default-src 'self' ... frame-ancestors 'none'`) and `X-Content-Type-Options: nosniff` are applied across all document previews.

