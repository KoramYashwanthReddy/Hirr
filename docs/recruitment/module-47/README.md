# Module 47 — Salary Transparency & Offer Comparison Workspace

## Executive Summary

Module 47 implements an enterprise-grade **Salary Transparency & Offer Comparison Workspace** for candidates on HirrApp. As a transparent and fair recruitment platform, HirrApp empowers job seekers to evaluate advertised compensation bands, understand the components of their employment offers, and compare opportunities side-by-side without misleading calculations, artificial salary estimates, or AI-generated predictions.

This module delivers:
1. **Advertised Salary Transparency**: Direct exposure of canonical employer-published compensation (`JobPosting.salaryMin`, `salaryMax`, `payPeriod`, `currency`, `compensationType`, `benefits`). Missing or undisclosed compensation is presented honestly as `UNDISCLOSED` without fabricating numbers.
2. **Personal Offer Compensation Workspace**: Candidate-specific inspection of contractual employment terms (`JobOffer`), categorizing compensation into fixed base, variable bonus, one-time joining bonuses, equity grants, and non-cash benefits.
3. **Strict Domain Categorization**:
   - **Advertised Compensation**: Published hiring guidance, not a confirmed offer.
   - **Personal Offer Compensation**: Contractually binding terms extended to an authorized candidate.
   - **Comparison Estimates**: Derived from disclosed components under documented normalization rules.
4. **Pay-Period Normalization Engine**: Standardized conversion across `HOURLY` (2,080 annual working hours basis), `WEEKLY` (52 weeks), `BI_WEEKLY` (26 periods), `MONTHLY` (12 months), and `ANNUAL` schedules with explicit disclosures.
5. **Currency Guardrails**: Preserves source contractual currency (INR, USD, EUR, GBP) and prohibits misleading numerical comparisons between differing currencies without certified exchange rates.
6. **Side-by-Side Comparison Matrix**: Flexible side-by-side evaluation of up to 6 records across job advertisements and personal offers with distinct provenance tags.
7. **Saved Comparisons Persistence**: Candidate-isolated workspaces (`candidate_saved_comparisons`) that dynamically resolve current canonical data to prevent stale cached drift.
8. **Candidate Frontend Workspace**: Fully responsive, accessible Vanilla JavaScript workspace (`salary-comparison.html`, `salary-comparison.js`, `salary-comparison.css`) integrated into candidate topbar navigation and job detail pages.
9. **Automated Verification Test Suite**: Verified via `SalaryTransparencyAndOfferComparisonWorkspaceTest` (8 tests) and regression verification across Modules 25 & 26 (35 tests) passing with 100% success.

---

## Deliverables Index

| Deliverable | File Path | Focus |
| :--- | :--- | :--- |
| **01. Overview** | [`README.md`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/recruitment/module-47/README.md) | Module objectives, scope, non-goals, and verification status |
| **02. Audit** | [`existing-implementation-audit.md`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/recruitment/module-47/existing-implementation-audit.md) | Baseline inspection of job compensation and offer models |
| **03. Domain Model** | [`compensation-domain-model.md`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/recruitment/module-47/compensation-domain-model.md) | Component classifications, provenance, and calculation rules |
| **04. Workflows** | [`salary-transparency-workflows.md`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/recruitment/module-47/salary-transparency-workflows.md) | Advertised compensation, offer breakdown, and comparison journeys |
| **05. API Contracts** | [`api-contracts.md`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/recruitment/module-47/api-contracts.md) | Endpoints, DTO models, normalization schemas, and error responses |
| **06. Database & Migration** | [`database-and-migrations.md`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/recruitment/module-47/database-and-migrations.md) | Migration V111.1 script, table design, constraints, and indexes |
| **07. Security & Privacy** | [`security-and-privacy.md`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/recruitment/module-47/security-and-privacy.md) | Ownership validation, tenant isolation, and offer confidentiality |
| **08. Frontend Integration** | [`frontend-integration.md`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/recruitment/module-47/frontend-integration.md) | Responsive comparison workspace, UI chips, and navigation integration |
| **09. Test Results** | [`test-results.md`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/recruitment/module-47/test-results.md) | Unit, integration, security, and regression test execution evidence |
| **10. Defect & Risk Register** | [`defect-and-risk-register.md`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/recruitment/module-47/defect-and-risk-register.md) | Identified risks, calculations integrity, and mitigations |
| **11. Completion Report** | [`completion-report.md`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/recruitment/module-47/completion-report.md) | Final acceptance sign-off for Module 47 |

