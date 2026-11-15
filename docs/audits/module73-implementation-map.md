# HirrApp Module 73 Implementation Map

## Harassment, Abuse, Impersonation & Misconduct Reporting
**Phase 15 — Trust, Safety & Confidential Investigations**
**Module 73 of 120**

---

### 1. Architectural Scope & Boundaries
- **Primary Domain**: Privacy-conscious reporting intake, classification, urgency assessment, and investigator triage for harassment, abuse, impersonation, and recruitment misconduct.
- **Previous Module**: Module 72 — Fraudulent Jobs, Suspicious Companies & Recruitment Scam Investigations (`V283_1`).
- **Foundational Integration**: Module 71 — Trust and Safety Service & Restricted Investigation Management (`TSI-YYYY-XXXX`).
- **Next Module Boundary**: Module 74 — Investigation Evidence, Confidentiality Controls & Authorized Enforcement. (STRICTLY FROZEN: No `V285_` migrations, no premature enforcement engines).
- **Terminal Database Migration**: `V284_1__harassment_abuse_impersonation_and_misconduct_reporting.sql`.

---

### 2. Core Principles & System Invariants
1. **Honest System / Allegation Invariant**: A user report or automated urgency indicator is strictly an allegation, not proof. No automatic punishment, account restriction, or public labeling occurs on submission.
2. **Reporter Privacy & Isolation**: Ordinary users can only access reports they submitted. Reporters cannot see private investigator notes, risk indicators, or restricted investigation outcomes.
3. **Company & Recruiter Cross-Isolation**: Platform employers, company owners, and recruiters are barred from discovering or reading reports filed against their companies or recruiters.
4. **Separation of Duties (SoD)**: Protective action recommendations cannot be self-approved by the requesting investigator and mandate review by manager/admin tier.
5. **Auditor Zero-Mutation Guard**: `ROLE_SUPPORT_AUDITOR` possesses comprehensive read-only oversight across all triage queues and reports, but is strictly prohibited from mutating data, recording triage decisions, or executing recommendations.

---

### 3. Subsystem Breakdown
- **Architecture Catalog**: `src/main/resources/architecture/misconduct-reporting-catalog.json`
- **Database Migration**: `src/main/resources/db/manual/V284_1__harassment_abuse_impersonation_and_misconduct_reporting.sql`
- **Entities & Repositories**: `com.hyrrapp.modules.support.trustsafety.misconduct`
- **DTOs**: `com.hyrrapp.modules.support.trustsafety.misconduct.dto`
- **Security Evaluator**: `SupportSecurityEvaluator.java` extended for Module 73
- **Services**: `MisconductReportService`, `MisconductTriageService`, `MisconductRecommendationService`
- **Controllers**: `MisconductReportSubmissionController`, `MisconductTriageController`, `MisconductRecommendationController`
- **Frontend Specialist Workspace**: `frontend/app/trust-safety-specialist/`
- **Testing**:
  - JUnit 5: `src/test/java/com/hyrrapp/modules/support/trustsafety/MisconductReportingInvestigationTest.java`
  - Node AC Runner: `frontend/tests/module73-harassment-abuse-impersonation-misconduct.test.mjs`

