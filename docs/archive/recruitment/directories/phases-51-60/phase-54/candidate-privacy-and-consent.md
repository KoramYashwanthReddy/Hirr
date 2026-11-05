# Module 54: Candidate Privacy & Consent Framework

## 1. Candidate Consent & Eligibility Model

In accordance with global privacy regulations (GDPR, CCPA) and HirrApp's candidate-centric charter, recruiters cannot arbitrarily pool candidates who have not established a relationship or expressed hiring interest.

Candidate eligibility for talent pools and candidate rediscovery is governed by a strict two-pillar predicate:

$$\text{Eligible}(C, Comp) \iff \text{HasDirectApplication}(C, Comp) \lor \left(\text{VisibilityMode}(C) \neq \text{PRIVATE} \land \text{RecruiterSignal}(C) = \text{true}\right)$$

### 1.1 Direct Application Relationship
If candidate $C$ has previously submitted a job application to company $Comp$ (`job_applications.company_id == :companyId`):
- The candidate is eligible for rediscovery by recruiters at $Comp$.
- Direct application contact information and submitted resume documents can be viewed by the hiring team within the company.

### 1.2 Open Recruiter Signal
If candidate $C$ has **not** applied to company $Comp$, they are only discoverable if:
- Their profile visibility is **not** `PRIVATE` (`PUBLIC`, `NETWORK_ONLY`, or `RECRUITERS_ONLY`), **AND**
- Their `recruiter_signal` flag in `UserProfilePrivacy` is set to `true` (indicating an active willingness to be contacted by verified recruiters).

If either condition is violated (e.g. candidate disables recruiter signal), the candidate is **immediately excluded** from all rediscovery queries and cannot be added to any talent pool.

---

## 2. Dynamic Real-Time Re-evaluation

A past application or initial candidate signal does not constitute irrevocable blanket consent:
1. When dynamic saved cohorts are executed, every candidate match is re-evaluated against the candidate's current `UserProfilePrivacy` entity in real-time.
2. If a candidate switches their profile to `PRIVATE`, they are instantly omitted from subsequent cohort execution results.

---

## 3. Contact & Resume Masking Rules

When a candidate is pooled or discovered via general recruiter signal (without a prior application to the company):
- **Email Masking:** Unless `user_profile_privacies.show_email` is `true`, the candidate's email is obscured (`a***@domain.com`).
- **Phone Masking:** Unless `user_profile_privacies.show_phone` is `true`, phone numbers are replaced with `Masked`.
- **Resume Masking:** Unless `user_profile_privacies.show_resumes` is `true`, resume URLs are withheld (`hasResume = false`, `resumeUrl = null`).

This prevents unsolicited mass extraction while giving candidates complete autonomy over their sensitive personal identifiers.

