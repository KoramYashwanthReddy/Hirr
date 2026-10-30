# HirrApp Module 09 — Threat Model & Security Risk Register

**Document Reference:** `docs/architecture/recruitment/module-09/module-09-threat-model-and-security-risk-register.md`  
**Module ID:** Module 09  
**Module Name:** Recruitment Security, Tenant Isolation & Data Integrity Architecture  
**Phase:** Phase 2 — Database, Security & Core Engine Architecture  
**Status:** COMPLETE / CANONICAL SPECIFICATION  
**Date:** October 2026  
**Auditor:** Principal Application Security Architect & Threat Modeling Specialist  

---

## 1. Threat Modeling Methodology

The HirrApp recruitment platform threat model is evaluated using the **STRIDE** methodology (Spoofing, Tampering, Repudiation, Information Disclosure, Denial of Service, Elevation of Privilege) combined with empirical repository inspection of `careertrack-backend`.

Every threat in this register is grounded in verified code paths, architectural boundary gaps, or distributed systems risks.

---

## 2. Comprehensive Security Risk Register (22 Key Threat Scenarios)

| Threat ID | Threat Name & STRIDE Category | Affected Asset | Existing Controls Supported by Evidence | Current Gap & Vulnerability Vector | Severity | Proposed Mitigation & Downstream Module | Residual Risk |
| :--- | :--- | :--- | :--- | :--- | :---: | :--- | :--- |
| **THR-09-01** | **Cross-Tenant Data Disclosure** (Info Disclosure) | Candidate Applications, Requisitions | `TenantAuthorizationService` validates explicit tenant ID in request. | `TenantContextFilter.isStrictTenantScopedPath` omits recruitment endpoints (`/api/applications`, `/api/interviews`). | **CRITICAL** | Extend filter path matcher to cover all recruitment paths; enforce PostgreSQL RLS (Module 10, 11). | Low |
| **THR-09-02** | **Broken Object Level Auth (IDOR)** (Info Disclosure) | Applications, Interviews, Offers | Some controllers check `application.user.id`. | Probing sequential numeric IDs in `/api/applications/{id}` when company filter is missing. | **CRITICAL** | Require composite repository lookups (`findByIdAndCompanyId`); return 404 on cross-tenant probes (Module 10). | Low |
| **THR-09-03** | **Privilege Escalation via Authority Flattening** (Elevation of Privilege) | Recruiter & Hiring Manager APIs | `UserPrincipal.create()` checks active membership status. | Authorities from all active companies are flattened into a single set; role from Company A applies to Company B (Line 34). | **CRITICAL** | Bind authorities to `(companyId, role)` tuples in `UserPrincipal`; validate active tenant on every method (Module 10). | Low |
| **THR-09-04** | **Stale JWT Permissions** (Elevation of Privilege) | All Corporate APIs | `UserSessionService.isSessionValid()` checks token blacklist. | Token payload role claims do not update if member role changes mid-session (24-hour default expiry). | **HIGH** | Reduce JWT expiry to 15 mins with silent refresh; cache user permission version counter in Redis (Module 10). | Low |
| **THR-09-05** | **Candidate Privacy & Blind Review Violation** (Info Disclosure) | Candidate Resume, Identity, Demographics | `JobApplicationResponse` maps profile. | Candidate name and demographics currently returned to interviewers before scorecard submission. | **HIGH** | Implement dynamic Jackson filter masking candidate PII in `InterviewerController` (Module 15, 16). | Low |
| **THR-09-06** | **Unauthorized Interview Scorecard Snooping** (Info Disclosure) | Peer Interviewer Feedback | None in existing code. | Interviewer can view peer scorecards before submitting their own, causing evaluation bias. | **MEDIUM** | Filter scorecards in `getInterviewEvaluations` by `submittedByUserId` until user's own scorecard is SUBMITTED (Module 16). | Low |
| **THR-09-07** | **Unauthorized Offer & Salary Access** (Info Disclosure) | Offer Letters, Executive Salaries | None (Offer controller NOT FOUND). | Regular recruiters or interviewers viewing sensitive compensation details. | **HIGH** | Restrict `/api/v1/offers` to `COMPANY_ADMIN`, `COMPANY_OWNER`, and hiring manager lead (Module 18). | Low |
| **THR-09-08** | **Company Membership Manipulation** (Elevation of Privilege) | `company_members` table | `enforceCompanyMembership` checks `ACTIVE` status. | Unvalidated invitation endpoints allowing non-admins to invite members. | **HIGH** | Restrict invitation dispatch strictly to `COMPANY_ADMIN` and `COMPANY_OWNER` (Module 11). | Low |
| **THR-09-09** | **Mass Assignment on Application Update** (Tampering) | `JobApplication` Entity | `JobApplicationUpdateRequest` separates fields. | Missing validation allowing client to overwrite `status` or `companyId`. | **HIGH** | Exclude lifecycle status fields from all update DTOs; route state changes via state engine (Module 10). | Low |
| **THR-09-10** | **PII & Credential Leakage in Logs** (Info Disclosure) | Application Logs, ELK | `SafeHttpLoggingFilter` exists in billing module. | General recruitment controllers log email and candidate names in plaintext SLF4J statements. | **MEDIUM** | Standardize `SafeHttpLoggingFilter` globally across all recruitment packages (Module 10). | Low |
| **THR-09-11** | **Unsafe File Upload & Malicious Resumes** (Tampering / DoS) | Object Storage, Web Server | File size check in `JobApplicationService`. | Lack of MIME magic-byte verification allowing executable scripts uploaded as `.pdf`. | **HIGH** | Integrate Apache Tika magic-byte detection and ClamAV anti-virus scanning in resume upload (Module 10). | Low |
| **THR-09-12** | **Cross-Tenant Redis Cache Contamination** (Info Disclosure) | Redis Cache | `RedisKeyService` defines prefixes. | Inconsistent key building across modules allowing un-namespaced keys. | **HIGH** | Enforce mandatory `hirr:company:{companyId}:...` key template via `RedisKeyService` (Module 10). | Low |
| **THR-09-13** | **Background Job Tenant Context Loss** (Tampering) | Scheduled Tasks, Outbox Poller | None in background threads. | Scheduled worker running without `TenantContextHolder`, executing cross-tenant actions. | **HIGH** | Require background job runners to explicitly instantiate and tear down tenant context per batch (Module 10). | Low |
| **THR-09-14** | **Forged or Misrouted Domain Events** (Tampering) | Kafka / Event Consumers | `TransactionalOutboxService` writes to DB. | Missing HMAC signatures on event envelopes crossing service boundaries. | **MEDIUM** | Ingest CloudEvents 1.0 envelope with cryptographic producer signature (Module 10). | Low |
| **THR-09-15** | **Replay & Duplicate Event Processing** (Tampering) | `ReplayNonceGuard` in internal communication. | `ReplayNonceGuard` protects `/internal/**`. | Domain event consumers lack automated deduplication ledger table. | **HIGH** | Implement `event_consumption_ledger(event_id, consumer_group)` table across all consumers (Module 10). | Low |
| **THR-09-16** | **Unauthorized Admin Operation** (Elevation of Privilege) | Global Requisitions, Platform Settings | `resolveRoleOrAlias` fallback in test code. | Development alias resolver (`CustomUserDetailsService:44`) matching "admin" without password in dev profiles. | **CRITICAL** | Strictly isolate `resolveRoleOrAlias` to `@Profile("test")`; forbidden in production (Module 10). | Zero |
| **THR-09-17** | **Recruitment Entitlement Bypass** (Elevation of Privilege) | AI Sourcing, Bulk Exports | `EntitlementEvaluationService` evaluates feature codes. | Frontend hiding buttons without backend entitlement checks on API endpoints. | **HIGH** | Enforce `entitlementService.enforceFeatureAccess()` at controller method boundaries (Module 10, 22). | Low |
| **THR-09-18** | **Insecure Downgrade / Revocation** (Elevation of Privilege) | Subscription Features | `SubscriptionActivationService` updates status. | Cached entitlements persisting after subscription expires or payment fails. | **MEDIUM** | Listen to billing webhook events to purge Redis entitlement cache immediately (Module 10). | Low |
| **THR-09-19** | **Database Ownership Inconsistency** (Tampering) | PostgreSQL Foreign Keys | Basic foreign keys exist. | Child entities (Interviews) referencing parent Application of different tenant. | **HIGH** | Add composite foreign keys `FOREIGN KEY (application_id, company_id)` in DDL (Module 09/10). | Zero |
| **THR-09-20** | **Bulk Candidate Scraping & Enumeration** (Info Disclosure / DoS) | Candidate Search | `RateLimitingFilter` applies limits. | Search API allows large page sizes without CAPTCHA or aggressive rate limiting. | **MEDIUM** | Enforce max page size of 100; apply sliding-window rate limit of 60 req/min on search (Module 10). | Low |
| **THR-09-21** | **Inter-Service Credential Leakage** (Elevation of Privilege) | Internal Service Endpoints | `InternalServiceProperties` holds key. | Shared static secret key used across all microservices. | **HIGH** | Transition from shared static key to mTLS with Vault-issued X.509 certificates (Module 10). | Low |
| **THR-09-22** | **Missing Audit Evidence During Incident** (Repudiation) | Audit Logs | `TenantSecurityAuditLogger` logs denials. | Successful stage moves, deletions, and overrides lack mandatory structured audit trail. | **HIGH** | Implement unified immutable audit event dispatcher writing to `audit_events` table (Module 10). | Low |

---

**Next Artifact:** `module-09-security-verification-and-acceptance-plan.md`

