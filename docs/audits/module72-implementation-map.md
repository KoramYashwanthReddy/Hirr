# HirrApp Module 72 — Implementation Map
## Fraudulent Jobs, Suspicious Companies & Recruitment Scam Investigations

**Phase:** Phase 15 — Trust, Safety & Confidential Investigations  
**Module:** 72 of 120 (Phase 15 Specialized Domain)  
**Status:** IN PROGRESS  
**Dependencies:** Module 71 (Trust & Safety foundational investigation infrastructure), Job postings (`JobPosting`), Company profiles (`Company`), `JobFeedback` reports, and `SuperAdminJobService` / `SuperAdminCompanyService` moderation hooks.  
**Downstream Boundary:** Modules 73–75 (Zero premature harassment reporting platforms, advanced evidence chain-of-custody, or appeal analytics).

---

### 1. Architectural Overview & Deliverables Map

Module 72 delivers the specialized recruitment-integrity investigation capability within HirrApp's Trust and Safety System. It enables authorized investigators to identify, assess, investigate, document, escalate, and resolve potential recruitment fraud involving job postings, companies, recruiters, employment offers, and recruitment-related interactions.

```
+---------------------------------------------------------------------------------------------------+
| Module 72: Fraudulent Jobs, Suspicious Companies & Recruitment Scam Investigations                 |
+---------------------------------------------------------------------------------------------------+
|  1. Specialized Recruitment Investigation Context:                                                |
|     - Sub-types: FRAUDULENT_JOB, SUSPICIOUS_COMPANY, RECRUITMENT_SCAM, EMPLOYMENT_OFFER_FRAUD       |
|     - Direct links to authoritative JobPosting, Company, User, and Source Reports                |
|     - Historical snapshots of job/company state at investigation inception                        |
|                                                                                                   |
|  2. Structured Allegation & Indicator Management:                                                 |
|     - Categorized allegations (ADVANCE_FEE_SCAM, APPLICANT_PAYMENT_REQUEST, FAKE_JOB_OFFER, etc.) |
|     - Payment request circumstances documentation (purpose, reported amount, currency)            |
|     - Allegation verification states (UNVERIFIED, UNDER_REVIEW, SUBSTANTIATED, UNSUBSTANTIATED)   |
|     - Explainable risk indicators with plain-language explanations ("3 reports reference this job")|
|     - Indicator review & dismissal lifecycle (ACTIVE, REVIEWED_RELEVANT, DISMISSED)               |
|                                                                                                   |
|  3. Related Investigations & Case Linking:                                                        |
|     - Typed links: SAME_COMPANY, SAME_JOB, SHARED_REPORT, DUPLICATE_REPORT, FOLLOW_UP             |
|     - Non-destructive link removal; cross-case navigation without automatic merging               |
|                                                                                                   |
|  4. Authorized Protective-Action Recommendations:                                                 |
|     - Action types: REQUEST_COMPANY_VERIFICATION, RESTRICT_JOB_POSTING, REMOVE_JOB_POSTING, etc.  |
|     - Controlled lifecycle: DRAFT -> SUBMITTED_FOR_REVIEW -> APPROVED / REJECTED -> EXECUTED      |
|     - Separation of duties: Requester cannot self-approve; manager/lead authorization required    |
|     - Traceable integration with existing SuperAdminJobService/SuperAdminCompanyService hooks     |
|                                                                                                   |
|  5. Structured Resolution & Findings:                                                             |
|     - Findings: INSUFFICIENT_INFORMATION, POLICY_CONCERN_IDENTIFIED, VIOLATION_SUBSTANTIATED, etc.|
|     - Explicit distinction between allegations, observed facts, assessments, and final decisions |
|     - Seamless integration with Module 71 closure & reopening (preserving historical findings)   |
|                                                                                                   |
|  6. Dedicated Queues & Frontend Workspace:                                                        |
|     - Specialized queues: JOB_INVESTIGATIONS, COMPANY_INVESTIGATIONS, SCAM_INVESTIGATIONS, etc.   |
|     - Interactive inspector modals for Job context, Company context, Allegations, Indicators,    |
|       and Recommendation review.                                                                  |
|                                                                                                   |
|  7. Security & Governance:                                                                        |
|     - Company cross-isolation: Company owners/recruiters cannot view internal investigations      |
|     - Candidate privacy: Zero exposure of candidate PII/resumes                                   |
|     - Auditor Zero-Mutation Guard: Read-only access for ROLE_SUPPORT_AUDITOR                      |
+---------------------------------------------------------------------------------------------------+
```

---

### 2. Component Deliverable Mapping

| Component | Target File | Responsibility |
|:---|:---|:---|
| **Architecture Specification** | `src/main/resources/architecture/recruitment-integrity-investigation-catalog.json` | Formal specification, sub-types, scam categories, finding categories, and recommendation policies |
| **Database Migration** | `src/main/resources/db/manual/V283_1__fraudulent_jobs_suspicious_companies_and_recruitment_scam_investigations.sql` | 5 tables: `trust_safety_recruitment_investigations`, `trust_safety_recruitment_allegations`, `trust_safety_risk_indicators`, `trust_safety_protective_recommendations`, `trust_safety_related_investigation_links` |
| **Domain Entities** | `com.hyrrapp.modules.support.trustsafety.recruitment.entity.*` | `RecruitmentInvestigationEntity`, `RecruitmentAllegationEntity`, `TrustSafetyRiskIndicatorEntity`, `ProtectiveActionRecommendationEntity`, `RelatedInvestigationLinkEntity` |
| **JPA Repositories** | `com.hyrrapp.modules.support.trustsafety.recruitment.repository.*` | Repositories for recruitment investigation context, allegations, indicators, recommendations, and links |
| **DTO Layer** | `com.hyrrapp.modules.support.trustsafety.recruitment.dto.*` | Specialized request and response contracts for recruitment integrity cases, allegations, indicators, and recommendations |
| **Security Evaluator** | `com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator.java` | Module 72 evaluation rules, separation of duties for recommendation approval, Auditor Zero-Mutation Guard |
| **Service Layer** | `com.hyrrapp.modules.support.trustsafety.recruitment.service.*` | `RecruitmentIntegrityInvestigationService`, `RiskIndicatorService`, `ProtectiveActionService` & implementations |
| **REST Controllers** | `com.hyrrapp.modules.support.trustsafety.recruitment.controller.*` | `RecruitmentIntegrityInvestigationController`, `RiskIndicatorController`, `ProtectiveActionController` |
| **Frontend Workspace** | `frontend/app/trust-safety-specialist/*` | Recruitment Integrity workspace tab, 6 specialized queues, Job/Company inspection drawers, Allegations & Indicators drawers, Recommendation approval modals |
| **Automated Tests** | `src/test/java/com/hyrrapp/modules/support/trustsafety/RecruitmentIntegrityInvestigationTest.java` | 10 unit & security test cases verifying specialized intake, allegations, indicators, recommendation review, separation of duties, and company isolation |
| **Acceptance Suite** | `frontend/tests/module72-fraudulent-jobs-recruitment-scam-investigations.test.mjs` | 20 executable acceptance criteria verifying full-stack contract and workflows |
| **Implementation Report** | Artifact `module72-final-implementation-report.md` | Formal Section 22 report detailing architecture, security, API endpoints, schema, and test outcomes |

