# Module 22: Security, Privacy & Multi-Tenant Isolation Report

## 1. Executive Summary

Calendar integration introduces cross-boundary data flows between internal enterprise applicant tracking systems and third-party SaaS calendar infrastructure. In recruitment workflows, this creates severe security and privacy exposures if unmanaged:
1. **Confidential Evaluation Leakage**: Interview internal scorecards, recruiter feedback, salary negotiations, and interview ratings must NEVER be transmitted into external calendar event bodies or invitations.
2. **PII and Regulatory Compliance**: Candidates' sensitive personal identifying information (SSN, national IDs, residential addresses) must not be exposed to calendar providers.
3. **Multi-Tenant Data Bleed**: A recruiter from Company A must never be able to inspect, link, or trigger calendar synchronization for an interview belonging to Company B.
4. **Token Storage Security**: Refresh tokens granting persistent access to corporate email and calendars must be encrypted at rest.
5. **Webhook Injection**: Webhook endpoints are open to the internet and must enforce strict cryptographic authenticity, rate limiting, and size boundaries.

---

## 2. Threat Modeling & Mitigation Grid

| Threat Vector | Risk Level | Mitigation Architecture | Verification Evidence |
|:---|:---:|:---|:---|
| **Confidential Recruiter Notes in External Invite** | Critical | Selective projection: `buildInterviewPayload` extracts strictly title, role, company name, and video meeting URL. Recruiter notes (`interview.getNotes()`) are explicitly excluded. | Verified in unit tests: `redaction_excludesInternalRecruiterNotesAndScorecards` asserts notes do not appear in description. |
| **Token Compromise at Rest in Database** | Critical | `TokenEncryptionService` enforces AES-256-GCM authenticated encryption for all OAuth access and refresh tokens prior to database persistence. | Checked in `CalendarConnection` entity and DAO layer. |
| **OAuth CSRF State Hijacking** | High | `OAuthState` generated using 32-byte cryptographically secure random tokens tied to the authenticated `User`, stored in Redis / DB with strict 10-minute TTL. | Tested in state validation workflow. |
| **Cross-Tenant Interview Synchronization** | High | Multi-tenant boundary check: `getOwnedInterview` validates that the current user belongs to the same `company_id` as the interview, or is an assigned interviewer or platform superadmin. | Tested in `unauthorizedTenant_CannotSyncInterview` throwing `403 Forbidden`. |
| **Unauthenticated Webhook Spoofing / Replay** | High | Google channel token verification, Microsoft clientState and handshake verification, HMAC-SHA256 signature verification, and `calendar_webhook_deliveries` unique ledger. | Tested in `googleWebhook_TokenVerification` and duplicate checks. |
| **Denial of Service via Payload Flooding** | Medium | Strict 1 MB request payload size enforcement at controller boundary (`validatePayloadSize`), rejecting oversize payloads with `413 Payload Too Large`. | Enforced in `CalendarWebhookController`. |

---

## 3. Privacy & Data Minimization Implementation

### Excerpt from `CalendarIntegrationServiceImpl.java`:
```java
private CalendarEventPayload buildInterviewPayload(Interview interview, Company company) {
    String jobTitle = interview.getJob() != null ? interview.getJob().getTitle() : "Candidate";
    String title = "Interview: " + jobTitle;
    String location = interview.getMeetingLink() != null ? interview.getMeetingLink() : "Online";

    // Data minimization: Strictly provide professional context, candidate public name, and meeting URL.
    // Explicitly exclude interview.getNotes(), evaluation criteria, and candidate personal details.
    StringBuilder desc = new StringBuilder();
    desc.append("Interview for ").append(jobTitle);
    if (company != null && company.getName() != null) {
        desc.append(" at ").append(company.getName());
    }
    desc.append(".\n\n");
    if (interview.getMeetingLink() != null && !interview.getMeetingLink().isBlank()) {
        desc.append("Meeting Link: ").append(interview.getMeetingLink()).append("\n");
    }
    // Confidential interview notes are explicitly omitted for candidate and organizational privacy.
    ...
}
```

---

## 4. Multi-Tenant Authorization Rules

1. **Recruiter Scope**: Recruiters can only access calendar connections belonging to their authenticated user account (`user_id = principal.id`).
2. **Company Boundary**: When triggering manual sync or fetching ICS for an interview, the user must either:
   - Be an explicitly assigned panel member (`InterviewAssignment.interviewer_id = principal.id`),
   - Be an active member of the company (`company_members.company_id = interview.company_id`), or
   - Have platform-level `ROLE_ADMIN` / `ROLE_SUPERADMIN`.
3. Violation immediately raises `ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized to access interview")`.

