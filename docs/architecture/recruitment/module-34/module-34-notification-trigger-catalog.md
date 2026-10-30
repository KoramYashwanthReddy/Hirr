# Module 34 — Notification Trigger Catalog

## 1. Domain Event & Trigger Mappings
The following table outlines the recruitment domain events that trigger notifications, the default channels utilized, recipient roles, and operational mandatoriness:

| Trigger Event Type | Target Recipients | Default Channels | Mandatory? | Business Rationale |
|---|---|---|---|---|
| `HIRING_DECISION_RECORDED` | Candidate, Hiring Team | IN_APP, EMAIL | No | Informs team that stage evaluation is complete |
| `HIRING_DECISION_APPROVED` | Recruiter, Hiring Lead | IN_APP, EMAIL | No | Triggers next stage in approval hierarchy |
| `JOB_OFFER_GENERATED` | Hiring Approvers | IN_APP, EMAIL | Yes | Required for internal compensation approvals |
| `JOB_OFFER_DELIVERED` | Candidate | IN_APP, EMAIL | Yes | Official delivery of job offer letter & contract |
| `JOB_OFFER_ACCEPTED` | Recruiter, Hiring Manager | IN_APP, EMAIL | Yes | High-priority hiring signal triggering pre-hire |
| `JOB_OFFER_EXPIRED` | Candidate, Recruiter | IN_APP, EMAIL | Yes | Formal notice of offer expiration |
| `JOB_OFFER_REVISION_REQUESTED` | Recruiter, Compensation Team | IN_APP, EMAIL | Yes | Offer negotiation request requiring action |
| `INTERVIEW_CREATED` | Candidate, Interviewers | IN_APP, EMAIL | Yes | Calendar and schedule confirmation |
| `INTERVIEW_CANCELLED` | Candidate, Interviewers | IN_APP, EMAIL | Yes | Schedule revocation and calendar removal |
| `INTERVIEW_REMINDER_DUE` | Candidate, Interviewers | IN_APP, EMAIL | No | 24-hour and 1-hour interview reminder alerts |
| `PRE_HIRE_VERIFICATION_INITIATED` | Candidate | IN_APP, EMAIL | Yes | Formal request for background check & documents |
| `FINAL_HIRING_CONFIRMED` | Candidate, HR Ops | IN_APP, EMAIL | Yes | Binding onboarding confirmation |

