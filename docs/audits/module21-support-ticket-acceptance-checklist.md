# Module 21 Acceptance Checklist: Support Ticket Service & Unique Reference Management

## 1. Requirement & Architecture Acceptance

- [x] **Frozen Roadmap Compliance**: Implements Module 21 (Phase 5, Module 1 of 5) strictly. Does not implement Module 22, 23, or 24.
- [x] **Canonical Ticket Entity**: Modeled with internal `id BIGSERIAL` and collision-resistant `public_reference VARCHAR(32) UNIQUE`.
- [x] **Unique Public Reference Generation**: Prefix `HIRR-`, 8 random chars from `23456789ABCDEFGHJKLMNPQRSTUVWXYZ`, `SecureRandom`, bounded retry loop (5 max).
- [x] **Server-Derived Identity**: Client cannot specify or spoof requester ID; derived strictly from authenticated user.
- [x] **Initial Status Invariant**: Newly created tickets are initialized strictly to `OPEN` status with version `0`.
- [x] **Company Tenant Scope Isolation**: Supports optional `company_id` validated against Module 20 tenant boundary rules.
- [x] **Anti-IDOR Protection**: Access enforcement fails closed with `404 Not Found` (`ResourceNotFoundException`) on cross-tenant or unauthorized ticket lookups to prevent resource enumeration.
- [x] **Support Agent Access**: Support agents with company scope, personal triage permissions, or global admin role can retrieve tickets.
- [x] **Audit Ledger Integration**: All creation events, successful retrievals, and blocked IDOR attempts are recorded in `support_ticket_audits`.

---

## 2. Database & Migration Artifacts

- [x] **Migration Script**: `src/main/resources/db/manual/V237_1__support_ticket_service_and_unique_ticket_references.sql` created.
- [x] **Schema Synchronization**: `src/main/resources/db/schema.sql` synchronized with delimiter `^^^`.
- [x] **Machine-Readable Catalog**: `src/main/resources/architecture/support-ticket-catalog.json` contains baseline tickets, audits, and security guarantees.

---

## 3. Frontend & Administrative UI

- [x] **Customer Ticket Submission**: Form with subject, description, priority, and company scope inputs.
- [x] **Public Reference Display**: Displays newly generated public reference (`HIRR-XXXXXXXX`) upon submission.
- [x] **My Tickets View**: Paginated list filtered to current authenticated user.
- [x] **Support Agent Console**: Queue with status filtering and company tenant scope filtering.
- [x] **Audit & Reference Ledger**: Table displaying full operation history, IP, and outcome status.
- [x] **Admin Navigation**: Registered in `frontend/app/admin/index.html` and `frontend/app/admin/script.js`.

---

## 4. Automated Testing & Verification

- [x] **Backend Unit Tests**: `SupportTicketServiceTest.java` (12 unit tests).
- [x] **Backend Controller Tests**: `SupportTicketControllerTest.java` (6 MockMvc tests).
- [x] **Frontend Governance Tests**: `frontend/tests/support-ticket-governance.test.mjs` (5 test suites).

