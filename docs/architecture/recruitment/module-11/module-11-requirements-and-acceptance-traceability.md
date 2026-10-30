# HirrApp Recruitment Architecture — Module 11
## Requirements & Acceptance Traceability Matrix

### 1. Requirements Traceability Overview
This matrix maps the governance requirements, business rules (`REC-001` through `REC-008`), and audit remediation targets identified in Modules 01–10 to the tangible implementation deliverables created in Module 11.

---

### 2. Traceability Matrix

| Requirement / Rule ID | Source Module | Requirement Summary | Implementation Deliverable | Test Case Verification | Status |
|---|---|---|---|---|---|
| **REC-001** | Module 02 / 10 | Reapplication Policy & 90-Day Cooldown Enforcement | `V91_1.sql` (Index `idx_job_applications_cooldown_check`), `JobApplicationRepository.findTopByJobIdAndUserIdOrderByCreatedAtDesc` | `RecruitmentDomainIntegrityTest#testApplicationCooldownAndActiveQueryConventions` | **VERIFIED** |
| **AUD-RISK-001** | Module 03 / 05 | Missing Job Offers Domain Persistence Table | `V91_1.sql` (`job_offers`, `offer_terms`, `offer_negotiations`), `JobOffer.java`, `JobOfferRepository.java` | `RecruitmentDomainIntegrityTest#testJobOfferTenantIsolationAndVersioning` | **VERIFIED** |
| **AUD-RISK-004** | Module 03 / 09 | Unconstrained Duplicate Active Applications | `V91_1.sql` (Partial unique index `uk_active_job_application`), `JobApplicationRepository.existsByJobIdAndUserIdAndStatusNotIn` | `RecruitmentDomainIntegrityTest#testApplicationCooldownAndActiveQueryConventions` | **VERIFIED** |
| **AUD-RISK-005** | Module 03 / 09 | Missing Explicit Tenant Column on Interviews | `V91_1.sql` (`interviews.company_id`), `Interview.java`, `InterviewRepository.findByIdAndCompanyId` | `RecruitmentDomainIntegrityTest#testInterviewTenantIsolationAndIntegrity` | **VERIFIED** |
| **AUD-RISK-006** | Module 03 / 10 | Optimistic Concurrency Locking on Mutable Entities | `V91_1.sql` (`version` columns), JPA `@Version` on `JobApplication`, `Interview`, `HiringDecision`, `JobOffer` | `RecruitmentDomainIntegrityTest#testJobOfferTenantIsolationAndVersioning`, `#testInterviewTenantIsolationAndIntegrity`, `#testHiringDecisionTenantIsolationAndVersioning` | **VERIFIED** |
| **SEC-TENANT-001** | Module 09 | Cross-Tenant Repository Query Isolation | Tenant-scoped repository methods (`findByIdAndCompanyId`) across all recruitment repositories | Cross-tenant negative assertion tests in `RecruitmentDomainIntegrityTest` | **VERIFIED** |

---

### 3. Acceptance Verification Sign-Off
All acceptance criteria for Module 11 have been met:
- [x] Forward migration `V91_1` authored, verified, and aligned with `schema.sql`.
- [x] Canonical domain entities (`JobOffer`, `OfferTerm`, `OfferNegotiation`) created.
- [x] `Interview`, `HiringDecision`, and `JobApplication` updated with tenant and concurrency hardening.
- [x] Repository query conventions strictly enforce `companyId` boundaries.
- [x] 100% test pass rate across new and regression suites.
- [x] Zero port 5432 disruptions; zero destructive DDL operations.
