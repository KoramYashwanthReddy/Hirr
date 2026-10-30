# Candidate Fraud Reporting & Investigation

## 1. Candidate Reporting Lifecycle

Candidates encountering suspicious job listings can report them via the Job Detail UI or via `POST /api/v1/jobs/{jobId}/reports`.

### Fraud Categories:
- `SUSPECTED_FRAUD`: General scam, fake company, phantom job.
- `FEE_OR_PAYMENT_REQUEST`: Demanding upfront money, training fees, or equipment payments.
- `SUSPICIOUS_CONTACT`: Directing off-platform to personal WhatsApp, Telegram, or unverified wire services.
- `EMPLOYER_IMPERSONATION`: Claiming to represent a known brand without legitimate affiliation.
- `MISREPRESENTED_COMPENSATION`: False salary promises, bait-and-switch compensation.
- `DISCRIMINATORY_CONTENT`: Violations of employment equality regulations.
- `PHISHING_OR_EXTERNAL_LINK`: Malicious URLs or credential harvesters.
- `OTHER_POLICY_VIOLATION`: Other terms of service breaches.

---

## 2. Abuse Prevention & Integrity Safeguards

1. **Rate Limiting**:
   A user cannot submit more than 5 fraud reports within a sliding 1-hour window.
   Exceeding this limit triggers:
   `"Report submission limit exceeded (maximum 5 reports per hour). Please try again later."`

2. **Deduplication**:
   If a user already has an active, non-terminal report (`SUBMITTED`, `UNDER_INVESTIGATION`, `ACTION_REQUIRED`) for the same job, duplicate submissions are rejected:
   `"You have already submitted an active report for this job listing. Our trust and safety team is investigating."`

3. **Description Quality**:
   Descriptions must contain at least 10 characters detailing the violation.

4. **Safe Evidence Links**:
   URL checks ensure evidence links do not contain `javascript:`, `<script`, or executable binaries.

---

## 3. Confidential Reporter Protections

1. **Zero Public Exposure**:
   Neither the employer, nor other candidates, nor public API endpoints can see the reporter's user ID or email.
2. **Reporter Confirmation**:
   Reporters receive an opaque report reference code (`FRD-XXXXXXXX`) to track resolution status without exposing employer correspondence.
3. **Internal Triage**:
   SuperAdmins and compliance officers triage reports in the moderation workspace (`GET /api/v1/admin/job-reports`).

