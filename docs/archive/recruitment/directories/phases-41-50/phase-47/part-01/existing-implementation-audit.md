# Existing Implementation Audit — Salary Transparency & Offer Comparison

## 1. Audit Scope & Objectives

Prior to implementing Module 47, an architectural inspection of HirrApp was conducted to evaluate existing capabilities across:
1. `JobPosting` entity & services (`com.hyrrapp.modules.superadmin.entity.JobPosting`, `com.hyrrapp.modules.jobs.service`): Advertised compensation fields (`salaryMin`, `salaryMax`, `currency`, `payPeriod`, `compensationType`, `isSalaryDisclosed`, `isSalaryNegotiable`, `benefits`).
2. `JobOffer` entity & services (`com.hyrrapp.modules.recruitment.entity.JobOffer`, `com.hyrrapp.modules.recruitment.service.JobOfferService`, `OfferDeliveryAndNegotiationService`): Offer generation, terms, delivery, and candidate viewing.
3. Candidate Portal UI (`src/main/resources/static/app/user/`): Topbar navigation, job detail view, candidate applications view.
4. Database migrations: `V84_1` through `V110_1`.

---

## 2. Findings Matrix

| Domain | Pre-Module 47 State | Gap Identified | Remediation Applied |
| :--- | :--- | :--- | :--- |
| **Advertised Salary** | Canonical `JobPosting` stored salary min/max, but candidate-facing breakdown lacked annualized normalization and component decomposition. | Candidates comparing hourly vs annual jobs had to manually calculate annualized rates. | Added `AdvertisedSalaryDetailDto` with automated, documented pay-period normalization (`HOURLY`, `MONTHLY`, `ANNUAL`). |
| **Personal Offers** | Candidate could view individual offers via `CandidateOfferController`, but could not compare multiple offers side-by-side. | No unified comparison matrix to evaluate base salary, variable bonus, and equity across competing opportunities. | Built `SalaryComparisonService.compareCompensation` allowing side-by-side evaluation of offers and jobs. |
| **Decoupling of Trust** | Risk of conflating advertised salary guidance with guaranteed offer terms. | Interface might mislead candidate into expecting maximum advertised range as a confirmed offer. | Established strict domain labels: `"Employer Advertised Range"` vs `"Personal Employment Offer"`. |
| **Currency Comparison** | Raw numbers could be compared without regard to currency denomination. | Candidates comparing international USD offers with domestic INR jobs could see invalid sums. | Enforced currency guardrails: `currenciesMatch = false` flags differing currencies and provides clear warnings. |
| **Comparison Persistence** | No persistence for candidate comparison workspaces. | Candidates had to re-select records every session. | Created `candidate_saved_comparisons` table and service APIs with dynamic canonical resolution. |

---

## 3. Reused Architecture Foundations

1. **Offer Security**: Reused `JobOfferRepository` and authenticated candidate checks (`offer.getCandidateId().equals(candidate.getId())`).
2. **Canonical Data Integrity**: Reused canonical `JobPosting` and `JobOffer` entities as the single source of truth; saved comparisons only store foreign keys (`sourceType`, `sourceId`), preventing data drift.
3. **Audit Logging**: Integrated `SuperAdminAuditLogService` for auditing saved comparison events.

