# HirrApp Module 09 — Candidate Privacy & Sensitive Data Classification

**Document Reference:** `docs/architecture/recruitment/module-09/module-09-candidate-privacy-and-sensitive-data-classification.md`  
**Module ID:** Module 09  
**Module Name:** Recruitment Security, Tenant Isolation & Data Integrity Architecture  
**Phase:** Phase 2 — Database, Security & Core Engine Architecture  
**Status:** COMPLETE / CANONICAL SPECIFICATION  
**Date:** October 2026  
**Auditor:** Principal Application Security Architect & Privacy Compliance Specialist  

---

## 1. Data Classification Framework

All recruitment data processed by HirrApp is classified into ten standardized tiers to ensure compliance with GDPR (Art. 6, 9, 17), CCPA/CPRA, and EEOC anti-discrimination guidelines:

```
[ TIER 1: PUBLIC ] ------------------> Public Job Descriptions, Company Profile Overview
[ TIER 2: CANDIDATE PRIVATE ] -------> Candidate Contact Info, Date of Birth, Gender, Master Resume
[ TIER 3: APPLICATION IMMUTABLE ] ---> Application Submission Snapshot, Questionnaire Responses
[ TIER 4: SCREENING EVALUATION ] ----> Automated Rubrics, Screening Notes, Knockout Flags
[ TIER 5: INTERVIEW EVALUATION ] ----> Interview Schedules, Notes, Scorecards, Rubric Sliders
[ TIER 6: HIRING DELIBERATIONS ] ----> Hiring Recommendations, Approval Justifications
[ TIER 7: SENSITIVE FINANCIAL ] -----> Offered Base Salary, Bonus, Equity, Counter-Offers
[ TIER 8: PRE-HIRE VERIFICATION ] ---> Background Checks, Identity Documents, Criminal History
[ TIER 9: COMMUNICATIONS ] ----------> Recruiter-Candidate In-App & Email Messages
[ TIER 10: SECURITY AUDIT ] ---------> Immutable Access Logs, IP Addresses, Authentication Events
```

---

## 2. Comprehensive Privacy & Access Governance Matrix

| Data Classification Tier | Authorized Readers | Authorized Writers | Purpose Limitation | Proposed Retention (Pending Legal Review) | Deletion / Right to be Forgotten Policy | Analytics & Log Restrictions |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Tier 1: Public Job Data** | Public, All Users | Recruiter, Company Admin | Job advertising & talent discovery | Active while job published + 3 years archival | Full deletion upon request if no applicants attached. | Fully exposed in public search indexes & analytics. |
| **Tier 2: Candidate Private Data** | Candidate (Self), Authorized Recruiter | Candidate (Self) | Identification & employment contact | Active account lifetime + 180 days post-inactivity | Anonymized immediately upon GDPR deletion request. | Strictly forbidden in logs, URLs, error bodies, or shared analytics. |
| **Tier 3: Application Snapshot** | Candidate, Recruiter, Hiring Manager | Candidate (via Submit API) | Evaluating candidate suitability for specific job | 2 years from submission date (Statutory hiring dispute defense) | Pseudonymized upon GDPR request; audit transaction retained. | Aggregated into funnel metrics (anonymized). |
| **Tier 4: Screening Evaluation** | Recruiter, Hiring Manager, Company Admin | Recruiter, Screening Engine | Candidate qualification & knockout screening | 2 years post-application closure | Retained as corporate property; candidate name redacted on request. | Exposed as percentage pass rates in aggregate metrics. |
| **Tier 5: Interview Scorecards** | Interviewer (Assigned), HM, Recruiter, Admin | Assigned Interviewer | Technical & cultural competency evaluation | 2 years post-application closure | **Blind Review (REC-004):** Masked from interviewers until submission; strictly redacted from candidate. | Anonymized into interviewer calibration analytics. |
| **Tier 6: Hiring Decisions** | Hiring Manager, Company Admin, Owner | Hiring Manager, Company Admin | Candidate selection & two-person approval | 3 years post-hiring decision | Internal corporate record; immutable audit history. | Exposed as offer acceptance conversion rates. |
| **Tier 7: Sensitive Financial** | Candidate (on Offer), Recruiter Lead, Admin | Recruiter, Company Admin | Compensation benchmarking & offer contract | 7 years (Tax & payroll statutory compliance) | Cannot be deleted if offer was accepted/hired due to financial audits. | **STRICT REDACTION:** Omitted from all event streams and general logs. |
| **Tier 8: Pre-Hire Verification** | Pre-Hire Vendor, Company Admin | Vendor API, Company Admin | Background check & regulatory verification | 5 years post-verification | Highly sensitive; stored in encrypted vault (AES-256). | Completely excluded from analytics and read endpoints. |
| **Tier 9: Communications** | Candidate, Recruiter, Admin | Candidate, Recruiter | Coordination & candidate support | 1 year post-application closure | Candidate can request transcript download or deletion. | Excluded from public logs. |
| **Tier 10: Security Audit Logs** | Security Officer, Super Admin | Security & Auditing Subsystems | Fraud prevention, breach forensics & compliance | 7 years immutable write-once storage (WORM) | **EXEMPT FROM DELETION:** Legal mandate for SOC-2 / ISO 27001 auditability. | Passwords, tokens, PII stripped before ingestion. |

---

## 3. Blind Review & Need-to-Know Enforcement (REC-004)

To prevent cognitive bias and support diversity hiring compliance:
1. **Pre-Evaluation Redaction:** Before an interviewer submits their final scorecard for an interview round, the backend API dynamically masks candidate personal identifiers:
   - `candidateName` $\rightarrow$ `"Candidate #1042"`
   - `email`, `phone`, `address` $\rightarrow$ `null` / omitted
   - `profilePhotoUrl` $\rightarrow$ `"/assets/images/avatar-silhouette.png"`
   - `graduationYear` $\rightarrow$ Redacted
2. **Scorecard Isolation (Peer Blindness):** Interviewers cannot view the scorecards or qualitative notes submitted by other interviewers until their own scorecard has been formally submitted.
3. **Candidate Need-to-Know Boundary (REC-008):** Candidates receive milestone transparency (`"In Technical Review"`, `"Interviews Complete"`), but raw interviewer rubrics, internal comments, hiring manager justifications, and internal rejection codes are strictly redacted from all candidate endpoints.

---

## 4. Log, Error & URL Sanitization Mandates

To prevent inadvertent PII leakage through monitoring systems (DataDog, ELK, Sentry, CloudWatch):
1. **URL Paths:** Candidate email addresses and full names are strictly forbidden in URL query parameters or paths. All lookups must use synthetic numeric IDs or UUIDs (`/api/v1/applications/1042`, never `/api/v1/applications?email=john@example.com`).
2. **SLF4J Log Masking Filter:** The logging pipeline (`SafeHttpLoggingFilter`) intercepts all outbound log records and applies regex redaction to:
   - Email addresses: `[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}` $\rightarrow$ `***@***.***`
   - Phone numbers: `\+?[0-9\s-]{10,15}` $\rightarrow$ `***-***-****`
   - Compensation amounts: `"salary":\s*"[0-9.]+"` $\rightarrow$ `"salary": "[REDACTED]"`
3. **Exception Handling:** Exception messages returned to clients must never echo raw database column values or user-submitted sensitive strings.

---

**Next Artifact:** `module-09-api-and-frontend-security-requirements.md`

