# Side Effects Matrix: Events, Notifications, Outbox & Audit Trails

## 1. Overview

Every state transition across the recruitment pipeline initiates an atomic transaction with strictly defined side effects:
- Database record mutations (e.g. timestamps, user audits).
- Transactional Outbox event publishing (ensuring at-least-once inter-service and asynchronous delivery).
- Real-time notifications and audit log entries.
- Pipeline metric counter updates.

---

## 2. Transition Side Effects Catalog

| Aggregate & Transition | State Change | DB Mutations | Outbox Event Published | Notifications Dispatched | Audit Trail Logged |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Job Posting: Publish** | `DRAFT` $\to$ `ACTIVE` | `published_at = now()`, `status = 'ACTIVE'`, `version++` | `JOB_POSTING_PUBLISHED` | Alerts subscribed job seekers | Yes (`AuditAction.JOB_POSTING_PUBLISHED`) |
| **Job Posting: Close** | `ACTIVE` $\to$ `CLOSED` | `closed_at = now()`, `status = 'CLOSED'`, `version++` | `JOB_POSTING_CLOSED` | Unpublishes public career page listing | Yes (`AuditAction.JOB_POSTING_CLOSED`) |
| **Job Posting: Archive** | `CLOSED` $\to$ `ARCHIVED` | `archived_at = now()`, `status = 'ARCHIVED'`, `version++` | `JOB_POSTING_ARCHIVED` | None | Yes (`AuditAction.JOB_POSTING_ARCHIVED`) |
| **Application: Review** | `SUBMITTED` $\to$ `UNDER_REVIEW` | `status = 'UNDER_REVIEW'`, `updated_at = now()`, `version++` | `APPLICATION_STATUS_CHANGED` | Candidate status update notification | Yes (`AuditAction.APPLICATION_REVIEWED`) |
| **Application: Shortlist** | `UNDER_REVIEW` $\to$ `SHORTLISTED` | `status = 'SHORTLISTED'`, `updated_at = now()`, `version++` | `APPLICATION_SHORTLISTED` | Alerts hiring manager for scheduling | Yes (`AuditAction.APPLICATION_SHORTLISTED`) |
| **Application: Reject** | Any $\to$ `REJECTED` | `status = 'REJECTED'`, `rejection_reason = ...`, `rejected_at = now()`, `version++` | `APPLICATION_REJECTED` | Candidate polite rejection email (if non-silent) | Yes (`AuditAction.APPLICATION_REJECTED`) |
| **Application: Withdraw** | Any $\to$ `WITHDRAWN` | `status = 'WITHDRAWN'`, `withdrawn_at = now()`, `version++` | `APPLICATION_WITHDRAWN` | Alerts recruiter and hiring manager | Yes (`AuditAction.APPLICATION_WITHDRAWN`) |
| **Interview: Schedule** | Initial $\to$ `SCHEDULED` | `status = 'SCHEDULED'`, `scheduled_at = ...`, `created_at = now()` | `INTERVIEW_SCHEDULED` | Google Calendar / Outlook sync + candidate invite | Yes (`AuditAction.INTERVIEW_SCHEDULED`) |
| **Interview: Reschedule**| `SCHEDULED` $\to$ `RESCHEDULED` $\to$ `SCHEDULED` | `status = 'SCHEDULED'`, `scheduled_at = new_time`, `version++` | `INTERVIEW_RESCHEDULED` | Updated calendar invites dispatched | Yes (`AuditAction.INTERVIEW_RESCHEDULED`) |
| **Interview: Complete** | `SCHEDULED` $\to$ `COMPLETED` | `status = 'COMPLETED'`, `completed_at = now()`, `version++` | `INTERVIEW_COMPLETED` | Interviewer reminder to submit feedback scorecard | Yes (`AuditAction.INTERVIEW_COMPLETED`) |
| **Hiring Decision: Approve** | `PENDING` $\to$ `APPROVED` | `status = 'APPROVED'`, `decided_at = now()`, `version++` | `HIRING_DECISION_APPROVED` | Unlocks offer creation for recruiting team | Yes (`AuditAction.DECISION_APPROVED`) |
| **Job Offer: Approve** | `PENDING_APPROVAL` $\to$ `APPROVED` | `status = 'APPROVED'`, `approved_at = now()`, `version++` | `JOB_OFFER_APPROVED` | Alerts recruiter that offer is ready for delivery | Yes (`AuditAction.OFFER_APPROVED`) |
| **Job Offer: Deliver** | `APPROVED` $\to$ `DELIVERED` | `status = 'DELIVERED'`, `delivered_at = now()`, attempt logged | `JOB_OFFER_DELIVERED` | Secure portal notification & email to candidate | Yes (`AuditAction.OFFER_DELIVERED`) |
| **Job Offer: Accept** | `DELIVERED` $\to$ `ACCEPTED` | `status = 'ACCEPTED'`, `accepted_at = now()`, `version++` | `JOB_OFFER_ACCEPTED` | Alerts hiring manager, HR operations, recruiter | Yes (`AuditAction.OFFER_ACCEPTED`) |
| **Job Offer: Expire** | `DELIVERED` $\to$ `EXPIRED` | `status = 'EXPIRED'`, `version++` | `JOB_OFFER_EXPIRED` | Alerts recruiter that offer SLA breached | Yes (`AuditAction.OFFER_EXPIRED`) |
| **Pre-Hire: Final Confirm** | Workflow $\to$ `COMPLETED`, App $\to$ `HIRED` | Workflow `status = 'COMPLETED'`, App `status = 'HIRED'`, `hired_at = now()` | `CANDIDATE_HIRED` | Triggers employee provisioning & onboarding kickoff | Yes (`AuditAction.CANDIDATE_HIRED`) |

---

## 3. Transactional Outbox Guarantees

In accordance with Module 30 and Module 34 design:
1. All domain events above are inserted into the `transactional_outbox` table within the same ACID database transaction as the entity state update.
2. If the transaction rolls back, no event is committed or published.
3. The background outbox poller asynchronously pushes events to message brokers and downstream consumers with idempotent deduplication.

