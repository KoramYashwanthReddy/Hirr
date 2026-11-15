# HirrApp Enterprise Support End-to-End Workflow Specification

## 1. Overview & Canonical Ticket Lifecycle

This document specifies the end-to-end customer journeys, internal triage procedures, specialist escalation paths, and the canonical 14-state ticket finite state machine (FSM).

```
   [SUBMITTED] --------> [TRIAGED] --------> [ASSIGNED]
        |                    |                    |
        v                    v                    v
   [REJECTED]           [CANCELLED]          [IN_PROGRESS]
                                             /     |     \
                    +-----------------------+      |      +-----------------------+
                    v                              v                              v
           [WAITING_ON_CUSTOMER]         [WAITING_ON_INTERNAL]           [ESCALATED_TIER_2]
                    |                              |                              |
                    +-----------------------+      |      +-----------------------+
                                            \      |      /
                                             v     v     v
                                            [RESOLVED]
                                                |
                                                v
                                             [CLOSED]
                                                |
                                      +---------+---------+
                                      v                   v
                                 [REOPENED]          [ARCHIVED]
```

### 14 Canonical Ticket Lifecycle States

1. **SUBMITTED**: Customer or company user has created the ticket; intake validations passed.
2. **TRIAGED**: Automated or Tier 1 triage classified priority, category, and skill tag.
3. **ASSIGNED**: Allocated to a specific support agent or queue.
4. **IN_PROGRESS**: Agent has acknowledged and is actively investigating.
5. **WAITING_ON_CUSTOMER**: Agent requested additional information; customer SLA timer paused.
6. **WAITING_ON_INTERNAL**: Blocked on internal engineering, billing, or security review.
7. **ESCALATED_TIER_2**: Senior specialist or engineering tier engaged.
8. **ESCALATED_TIER_3**: Incident management or platform core team engaged.
9. **PENDING_APPROVAL**: Awaiting supervisory approval (e.g. refund, data modification).
10. **RESOLVED**: Solution delivered to customer; satisfaction survey dispatched.
11. **CLOSED**: Customer confirmed resolution or 72-hour auto-close threshold elapsed.
12. **REOPENED**: Customer replied within 14 days with unresolved issue.
13. **REJECTED**: Spam, duplicate submission, or abusive request rejected during triage.
14. **ARCHIVED**: Cold storage retention policy applied after 365 days.

---

## 2. Customer Journeys

### Journey WF-CUST-USER-01: Jobseeker / Candidate Application Support
- **Primary Actor:** `ROLE_USER` / Candidate
- **Trigger:** Candidate cannot submit application or video interview fails.
- **Preconditions:** Candidate is authenticated (or accesses unauthenticated emergency helpdesk).
- **Execution Steps:**
  1. Candidate navigates to `/app/support` or clicks "Help" inside the assessment modal.
  2. Submits ticket with job requisition ID, browser details, and error screenshot.
  3. System matches candidate email and verifies active application in HirrApp database.
  4. Ticket assigned to Candidate Experience Queue with 2-hour first response SLA.
  5. Agent responds with interview link reset; candidate confirms resolution.

### Journey WF-CUST-OWNER-01: Company Owner Enterprise Support Request
- **Primary Actor:** `ROLE_COMPANY_OWNER` / `ROLE_COMPANY_ADMIN`
- **Trigger:** Organization billing discrepancy or priority feature escalation.
- **Preconditions:** Authenticated user with valid company membership and active subscription.
- **Execution Steps:**
  1. Owner accesses Company Admin Settings -> Enterprise Support.
  2. System detects company subscription tier (e.g. `ENTERPRISE_GOLD`).
  3. Form provides priority routing with 30-minute first response SLA.
  4. Notification sent directly to Dedicated Account Support Lead.
  5. Resolution logged with impact summary and optional SLA credit.

---

## 3. Specialist Workflows

### Workflow WF-SPEC-TECH-01: Technical Support, Diagnostics & Problem Escalation
- **Primary Actor:** `ROLE_SUPPORT_SPECIALIST` (Technical Tier 2)
- **Trigger:** Tier 1 agent escalates ticket with tag `#technical_bug`.
- **Steps:**
  1. Specialist reviews system telemetry, correlation ID, and server logs.
  2. Specialist reproduces issue in staging environment matching customer configuration.
  3. If bug confirmed, links ticket to engineering Jira / linear problem record.
  4. Status set to `WAITING_ON_INTERNAL`; customer informed of problem ticket.
  5. Upon patch deployment, specialist validates in production and marks ticket `RESOLVED`.

### Workflow WF-SPEC-TS-01: Trust, Safety & Recruitment Fraud Investigation
- **Primary Actor:** `ROLE_TRUST_SAFETY_OFFICER`
- **Trigger:** Candidate reports suspicious recruiter requesting fees or phishing.
- **Steps:**
  1. Ticket immediately tagged `CONFIDENTIAL_SECURITY` and isolated from general agent view.
  2. System captures recruiter IP, job posting hash, and payment links mentioned.
  3. Trust officer places temporary hold on company hiring account if risk score > 80.
  4. Evidence gathered; if fraudulent, account banned and affected candidates notified.
  5. Full audit record persisted in compliance vault.

### Workflow WF-INCIDENT-01: Major Platform Incident Escalation
- **Primary Actor:** `ROLE_SUPPORT_LEAD` & `ROLE_SUPER_ADMIN`
- **Trigger:** Surge of >50 tickets in 5 minutes with error 500 or interview room disconnection.
- **Steps:**
  1. Automated anomaly detector triggers `support.incident.major_surge`.
  2. Support Lead declares P1 Incident and switches portal to "Degraded Service Banner".
  3. Standard ticket routing paused; common incident queue aggregates all incoming related tickets.
  4. Engineering incident commander provides live status updates propagated to customer banner.
  5. Upon incident closure, bulk update resolves all linked tickets with post-mortem link.

