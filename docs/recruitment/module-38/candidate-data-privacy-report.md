# Candidate Data Privacy, PII & Regulatory Compliance

## 1. Scope of Candidate Data
Recruitment workflows capture extensive sensitive Personally Identifiable Information (PII) and Special Category data:
- Full legal name, date of birth, personal email, phone number, physical address.
- Resume documents, portfolios, academic credentials, employment history.
- Current and expected compensation, equity requirements.
- Background check data: government ID numbers, criminal history verification records, credit check status.

---

## 2. Privacy & Confidentiality Safeguards

### 2.1 Compensation Privacy
- Expected and current salary details are restricted to `COMPANY_ADMIN` and assigned `RECRUITER`.
- Interviewers (`ROLE_INTERVIEWER`) are strictly barred from viewing candidate salary data or offer economics. The `InterviewEvaluationDTO` projection excludes all compensation fields.

### 2.2 Background Check & Verification Isolation
- Pre-hire verification cases (`PreHireWorkflow`, `VerificationCase`) are stored with strict access controls.
- Candidates can view the status of their own pre-hire onboarding via `/api/candidate/pre-hire/**`.
- Only authorized background check officers and company admins can inspect full verification case details.

### 2.3 Data Retention & Erasure (GDPR / CCPA)
- Candidate data is governed by retention policies defined in Module 33.
- Inactive candidate profiles past retention thresholds are queued for anonymization or cryptographic erasure.\n