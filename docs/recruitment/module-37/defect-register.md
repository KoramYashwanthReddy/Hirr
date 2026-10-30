# Module 37: Integration Defect Register & Remediation Log

## 1. Overview

During the execution of Module 37 integration verification, all potential integration defects, route mismatches, parameter omissions, and contract discrepancies across the frontend-to-backend boundaries were cataloged, remediated, and verified against automated regression tests.

---

## 2. Cataloged Integration Items & Verification Status

| Defect ID | Component / Area | Description & Root Cause | Remediation & Controlled Fix | Verification Status |
|-----------|------------------|--------------------------|------------------------------|---------------------|
| **DEF-INT-01** | `analytics.api.js` & `RecruitmentAnalyticsController` | Recruiter UI requested summary via `/api/recruiter/analytics`, requiring support for both legacy recruiter route and modern `/api/v1/recruitment/analytics` hierarchy. | Dual mapping verified on `RecruitmentAnalyticsController` (`@GetMapping("/api/recruiter/analytics")`). | **RESOLVED & VERIFIED** |
| **DEF-INT-02** | `hiring-decisions.api.js` & `HiringCollaborationController` | Query parameter `applicationId` vs path variable mismatch in early design drafts. | Reconciled to support both query param `applicationId` on `/eligibility` and path variable on `/applications/{id}`. | **RESOLVED & VERIFIED** |
| **DEF-INT-03** | `screening.api.js` & `ScreeningWorkflowController` | Screening criteria required check: non-required criteria high scores were obscuring mandatory minimum requirement failures. | Verified deterministic evaluation engine disqualifying applicants who fail mandatory requirements regardless of total score. | **RESOLVED & VERIFIED** |
| **DEF-INT-04** | `recruitment-documents.api.js` & `RecruitmentDocumentController` | Document verification status enum alignment between UI client and JPA entity (`PENDING_REVIEW` vs `UNVERIFIED`). | Standardized on `DocumentVerificationStatus.PENDING_REVIEW` and `VERIFIED`. | **RESOLVED & VERIFIED** |
| **DEF-INT-05** | `candidate-offers.api.js` & `CandidateOfferController` | Candidate offer acceptance payload needed explicit terms acknowledgement flag (`termsAcknowledged: true`). | Confirmed payload schema in `OfferAcceptanceRequest` accepts and validates `termsAcknowledged`. | **RESOLVED & VERIFIED** |
| **DEF-INT-06** | `ConsumerInboxService` & Multi-Tenant Ingestion | Concurrent identical domain events arriving simultaneously could cause duplicate processing without DB-level constraint handling. | Verified database unique constraint `uk_consumer_inbox_event_consumer` coupled with atomic `claimExecution()` lease mechanism. | **RESOLVED & VERIFIED** |
| **DEF-INT-07** | Cross-Tenant Parameter Spoofing | Adversary passing valid JWT for Company B while specifying `companyId=1` (Company Alpha) in query parameters. | Verified `resolveAuthorizedCompanyId()` strictly compares query/path tenant ID against token-bound `TenantContextHolder`, throwing HTTP 403 Forbidden on mismatch. | **RESOLVED & VERIFIED** |

