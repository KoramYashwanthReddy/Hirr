# Module 38: Recruitment Security, Authorization & Tenant-Isolation Verification

## 1. Executive Summary

Module 38 conducts a rigorous, evidence-based security verification of the **HirrApp Enterprise Recruitment Platform**. As an authoritative security and architectural audit, this module challenges the platform's security guarantees across authentication, multi-layer authorization (RBAC and ABAC), cross-tenant isolation, object-level confidentiality (IDOR protection), input validation, mass assignment prevention, web security, cryptographic token integrity, and infrastructure resilience.

The verification adheres to a strict principle of least privilege, proving through reproducible automated penetration tests that authenticated actors can access only the recruitment resources and operations they are explicitly authorized to access.

---

## 2. Scope & Objectives

The primary verification targets encompass:
1. **Cryptographic Authentication & Token Validation:** Enforce HMAC-SHA256 signature validation, algorithmic allowlisting (rejecting `none` or algorithm confusion), strict expiration checks, not-before clock skew controls, and disabled/suspended account rejection.
2. **Multi-Tenant Boundary Isolation:** Enforce absolute data segregation between tenant companies (Company Alpha vs. Company Beta). Prove that cross-company path, query, header, or payload parameter manipulations are deterministically rejected with `HTTP 403 Forbidden` or `HTTP 401 Unauthorized`.
3. **Role-Based Access Control (RBAC):** Audit and verify permissions across all implemented enterprise personas: `CANDIDATE` (User), `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`, `COMPANY_ADMIN`, `COMPANY_OWNER`, `ADMIN`, and `SUPER_ADMIN`.
4. **Object-Level Authorization & Confidentiality (IDOR Prevention):** Ensure candidates cannot access or tamper with other candidates' job offers, verification cases, or documents. Enforce blind review restrictions so interviewers cannot access peer evaluations prior to submitting their own.
5. **Mass Assignment & Request Validation:** Confirm that privileged fields (`status`, `approved`, `companyId`, `role`, `isCompensationExceptionApproved`) cannot be injected into DTOs to alter state.
6. **Defect Remediation:** Implement narrowly scoped fixes for confirmed vulnerabilities (including `ResponseStatusException` mapping in `GlobalExceptionHandler` and transition invariants in `ApplicationLifecycleEngineImpl`).
7. **Regression Guarantee:** Maintain 100% pass rates across previous recruitment test suites (Module 37 cross-service integration and Module 36 caching performance).

---

## 3. Technology Stack & Security Architecture

- **Language & Runtime:** Java 21, Spring Boot 3.x
- **Security Framework:** Spring Security 6.x with `@EnableMethodSecurity`, stateless `SessionCreationPolicy.STATELESS`
- **Authentication:** Cryptographic JWT via JJWT (`io.jsonwebtoken`) with 256-bit HMAC-SHA keys
- **Multi-Tenancy:** Custom `TenantContextFilter`, `TenantAuthorizationService`, and thread-safe `TenantContextHolder`
- **Database Engine:** PostgreSQL (Port 5432 preserved; verified in tests via isolated in-memory H2 `jdbc:h2:mem:hyrrapp_test`)
- **Caching & Key Namespaces:** Redis client caching with deterministic `:tenant:{id}:` prefixing via `RecruitmentCacheKeyService`

---

## 4. Documentation Map

The complete verification deliverables are documented in this directory:
- `security-repository-inventory.md`: Discovered security filters, controllers, and services.
- `threat-model.md`: Attack surfaces, assets, trust boundaries, and threat classifications.
- `role-permission-matrix.md`: Exhaustive mapping of roles to recruitment operations.
- `authentication-audit.md`: Cryptographic JWT validation, account lifecycle, and tokens.
- `authorization-audit.md`: Multi-layer authorization audit (URL, method, and domain logic).
- `tenant-isolation-report.md`: Cross-tenant attack tests and boundary enforcement.
- `candidate-data-privacy-report.md`: Candidate PII, applications, and document protections.
- `interview-offer-confidentiality-report.md`: Scorecard confidentiality and offer approval rules.
- `input-validation-and-mass-assignment.md`: Request validation and protected field enforcement.
- `web-security-review.md`: Injection defenses, CORS, CSRF, and security headers.
- `document-security-report.md`: Upload constraints, sanitized downloads, and preview headers.
- `cache-and-redis-security.md`: Tenant-isolated caching and invalidation behavior.
- `service-and-event-security.md`: Internal service HMAC tokens and consumer trust boundaries.
- `rate-limit-and-abuse-protection.md`: Tiered rate limiting and abuse controls.
- `secrets-and-configuration-audit.md`: Environment property auditing and secret safety.
- `security-findings-register.md`: Comprehensive defect log with severity and remediation.
- `security-test-plan.md`: Test architecture and scenario specifications.
- `security-test-results.md`: Complete Surefire execution logs and metrics.
- `remediation-and-rollback.md`: Detailed remediation analysis and rollback procedures.
- `requirements-traceability.md`: Traceability from security specifications to tests.
- `completion-report.md`: Executive sign-off and final security determination.

