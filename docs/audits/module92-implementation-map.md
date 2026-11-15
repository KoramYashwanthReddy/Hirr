# Module 92 — Implementation Map & Governance Specification
## Notification Service, Templates, Preferences & Delivery Governance

**Phase 19:** Automation, Notifications & Integrations  
**Module:** 92 of 120  
**Status:** In Progress / ACTIVE  

---

### 1. Architectural Scope & Boundary Definition
- **Module 91 Boundary:** Consumes dispatch events emitted by automation rules (`DISPATCH_NOTIFICATION` action) and ticket lifecycle events via canonical `CreateNotificationCommand`.
- **Module 92 Scope:**
  - Template management, validation, publication with immutable snapshots (`support_notification_template_versions`).
  - Safe interpolation engine blocking `<script>`, `javascript:`, data URIs, arbitrary expressions, and enforcing HTML entity escaping.
  - User and recipient channel preferences (`support_notification_preferences`) supporting quiet hours with timezone translation.
  - System policy enforcement (`support_notification_policies`) preventing regular user opt-out of mandatory security and compliance alerts.
  - Multi-channel delivery ledger (`support_notification_deliveries`) recording individual delivery attempts, statuses (`PENDING`, `DELIVERED`, `FAILED`, `SUPPRESSED`), and classified failure codes.
  - Recipient inbox management: unread count, paginated notifications, mark-as-read, mark-all-read.
  - Auditor Zero-Mutation Guard: `ROLE_SUPPORT_AUDITOR` is strictly read-only on template creation, updates, publication, and preference mutations.
- **Module 93 Boundary:** Does not duplicate background worker queues or advanced distributed retry policies; marks unconfigured or unreachable channels cleanly as `FAILED` or `SUPPRESSED` with structured failure categories.

---

### 2. Database Schema (`V295_6`)
- `support_notification_templates`
- `support_notification_template_versions`
- `support_notification_preferences`
- `support_notification_policies`
- `support_notification_records`
- `support_notification_deliveries`
- `support_notification_audit_events`

---

### 3. API Surface (`/api/v1/support/notifications/**`)
1. `GET /api/v1/support/notifications/templates` — List templates (Support staff, Auditor).
2. `GET /api/v1/support/notifications/templates/{templateId}` — Get template details and version history.
3. `POST /api/v1/support/notifications/templates` — Create draft template (Admin, Manager).
4. `PUT /api/v1/support/notifications/templates/{templateId}` — Update template draft (Admin, Manager).
5. `POST /api/v1/support/notifications/templates/{templateId}/publish` — Publish template to new immutable version (Admin, Manager).
6. `POST /api/v1/support/notifications/templates/preview` — Safe template preview with sample variables.
7. `GET /api/v1/support/notifications/preferences` — Get recipient notification preferences.
8. `PUT /api/v1/support/notifications/preferences` — Update recipient notification preferences.
9. `GET /api/v1/support/notifications/policies` — List mandatory categories and channel policies.
10. `POST /api/v1/support/notifications/dispatch` — Centralized notification dispatch endpoint (Support system/admin).
11. `GET /api/v1/support/notifications/inbox` — Recipient notification inbox (paginated, unread filtering).
12. `GET /api/v1/support/notifications/inbox/unread-count` — Quick unread badge count.
13. `PUT /api/v1/support/notifications/inbox/{recordId}/read` — Mark notification as read.
14. `PUT /api/v1/support/notifications/inbox/read-all` — Mark all user notifications as read.
15. `GET /api/v1/support/notifications/deliveries` — Admin delivery tracking & failure investigation ledger.
16. `GET /api/v1/support/notifications/dashboard` — Governance KPI metrics (total notifications, delivery rate, suppression rate, channel distribution).

---

### 4. Verification & Testing Matrix
- `NotificationGovernanceServiceTest.java`: Invariant tests verifying safe rendering, XSS sanitization, quiet hours logic, mandatory policy enforcement, version immutability, and auditor mutation rejection.
- `module92-notification-governance.test.mjs`: Complete Node.js acceptance suite testing end-to-end REST workflows, UI integration, security roles, and delivery governance.

