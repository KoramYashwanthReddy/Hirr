# Module 26 — Module 28 Communication Integration

## 1. Multi-Channel Communication Layer

Module 26 interfaces with `EmailCommunicationService` to reliably deliver recruitment documents and status changes to candidates and hiring team members.

### 1.1 Outbound Email Catalog

| Event Type | Recipient | Subject Line Template | Purpose |
| :--- | :--- | :--- | :--- |
| `OFFER_DELIVERED` | Candidate | "Formal Employment Offer Extended" / "Reminder: Formal Employment Offer Extended" | Primary offer delivery / follow-up reminder |
| `OFFER_ACCEPTED` | Recruiter / Hiring Team | "Formal Offer Accepted" | Alerts team that candidate accepted |
| `OFFER_DECLINED` | Recruiter / Hiring Team | "Offer Declined" | Alerts team that candidate declined |
| `OFFER_NEGOTIATION_SUBMITTED` | Recruiter / Hiring Team | "Offer Counterproposal Submitted" | Informs team of candidate counter-proposal |
| `OFFER_EXPIRED` | Candidate | "Offer Response Deadline Expired" | Notifies candidate that deadline passed |
| `OFFER_WITHDRAWN` | Candidate | "Employment Offer Rescinded" | Formal notification of offer cancellation |
| `OFFER_DEADLINE_EXTENDED` | Candidate | "Offer Deadline Extended" | Informs candidate of extended deadline |

---

## 2. In-App Notification Delivery

All critical events are simultaneously mirrored to `NotificationService` so that users logged into the platform receive instant notification pills and push updates.

* **Idempotency**: All notification commands include deterministic idempotency keys (`notif-deliv-*`, `notif-accept-*`, `notif-counter-*`, `notif-ext-*`).
* **Resource Linking**: Notifications carry `relatedResourceType = RelatedResourceType.APPLICATION` and `relatedResourceId = applicationId` to enable direct deep-linking in the UI.

