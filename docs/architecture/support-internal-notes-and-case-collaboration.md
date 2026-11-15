# Support Internal Notes, Private Discussions & Case Collaboration (Module 34)
## Enterprise Architectural Specification & Operating Model

---

### 1. Architectural Mission & Domain Boundaries

Module 34 delivers the authoritative **Internal Notes, Private Discussions & Controlled Case Collaboration Service** for the HirrApp Enterprise Support System (Phase 7, Module 4 of 5).

The primary responsibilities of Module 34 are:
1. **Strict Customer Isolation:** Completely separating private internal support staff collaboration from customer-facing ticket views, public conversation histories, and customer notification channels.
2. **Internal Note Lifecycle & Threaded Discussions:** Enabling support specialists to post operational triage notes and engage in 1-level threaded discussion replies without complex chat overhead.
3. **Server-Enforced Authorization:** Restricting note creation, discussion replies, and note retrieval strictly to authenticated support personnel (`ROLE_SUPPORT_AGENT`, `ROLE_SUPPORT_SPECIALIST`, `ROLE_SUPPORT_MANAGER`, `ROLE_SUPPORT_ADMIN`, `ROLE_ADMIN`, `ROLE_SUPER_ADMIN`).
4. **Tenant-Bounded Scope Isolation:** Enforcing organizational boundaries such that tenant-specific support personnel can only access internal notes for tickets associated with their assigned enterprise tenant or platform-wide `GLOBAL` tickets.
5. **Immutable Identity & Audit Logging:** Deriving note author attribution strictly from the authenticated security context and appending internal audit events to `support_ticket_history` (Module 25) with `INTERNAL_ONLY` visibility.

> [!IMPORTANT]
> **Strict Roadmap Non-Contamination:**
> Module 34 owns **Internal Notes, Private Support Discussions & Case Collaboration**.
> It intentionally does **NOT** own agent workload scheduling / skill-based routing (Module 35: *Agent Workload, Availability, Skills & Productivity Management*), customer-facing message lifecycle (Module 36), file attachments (Module 37), or external customer notification deliveries (Module 92).

---

### 2. Core Architectural Invariants

| Invariant | Principle | Enforcement Mechanism |
|---|---|---|
| **Strict Customer Isolation** | Internal notes and discussion replies are strictly excluded from customer-facing APIs, ticket timelines, search queries, and public DTOs. | Server-side query filtering, absence of note fields on `TicketDto`, and separate internal-only controllers. |
| **Server-Enforced Support Authorization** | Only authenticated personnel with designated support specialist or administrative roles can retrieve, create, or reply to internal notes. Non-staff callers receive `HTTP 403`. | SecurityFilterChain matchers in `SecurityConfig.java` and `@PreAuthorize` method security. |
| **Tenant-Bounded Scope Isolation** | Support agents can only access internal notes for tickets within their designated company scope or platform-wide `GLOBAL` scope. | Company scope check in `SupportInternalNoteServiceImpl.getAuthorizedTicket`. |
| **Authoritative Identity & Audit Trail** | Note authorship is derived directly from the authenticated security principal; internal note activities are logged to the ticket history ledger with `INTERNAL_ONLY` visibility. | Security context resolution and Module 25 `ticketHistoryService.recordActivity` integration. |
| **Anti-XSS & Content Sanitization** | All internal note and discussion content is treated as untrusted text, validated for length limits, and safely escaped to prevent stored cross-site scripting. | DTO `@Size(max = 4000)` validation, whitespace trimming, and UI `escapeHtml()` text rendering. |

---

### 3. Supported Operational Workflows

The catalog `support-internal-notes-catalog.json` defines four core operations:

1. **`CREATE_NOTE` (Top-Level Internal Note):**
   - **Preconditions:** Caller is authenticated support personnel. Ticket exists and matches tenant scope. Note content is non-blank and <= 4000 characters.
   - **Effects:** Creates a new top-level internal note (`parentNoteId == null`, `noteType == "NOTE"`). Logs `INTERNAL_NOTE_ADDED` with `INTERNAL_ONLY` visibility to the ticket history audit timeline.
2. **`REPLY_NOTE` (Private Threaded Discussion Reply):**
   - **Preconditions:** Parent note exists on the same ticket and is a top-level note (multi-level nesting is rejected). Caller is authorized support personnel.
   - **Effects:** Creates a discussion reply (`parentNoteId == parent.id`, `noteType == "DISCUSSION_REPLY"`). Increments parent `replyCount` and appends reply to parent's replies list. Logs `INTERNAL_REPLY_ADDED` to ticket history.
3. **`LIST_NOTES` (Ticket Internal Discussion Timeline):**
   - **Preconditions:** Caller is authenticated support personnel. Ticket matches tenant scope.
   - **Effects:** Retrieves all top-level notes for the ticket with nested replies, ordered chronologically.
4. **`GET_NOTE` (Single Note Inspection):**
   - **Preconditions:** Caller is authorized support personnel. Note exists and belongs to the specified ticket.
   - **Effects:** Retrieves the specified note along with its threaded replies.

---

### 4. REST API Contract & Security Controls

All internal note endpoints are mounted under `/api/v1/support/tickets/{ticketReference}/internal-notes` and require support roles (`ROLE_SUPPORT_AGENT`, `ROLE_SUPPORT_SPECIALIST`, `ROLE_SUPPORT_MANAGER`, `ROLE_SUPPORT_ADMIN`, `ROLE_ADMIN`, `ROLE_SUPER_ADMIN`):

| Endpoint | Method | Role Requirement | Description |
|---|---|---|---|
| `/api/v1/support/tickets/{ticketReference}/internal-notes` | `GET` | Support Staff / Admin | Lists top-level internal notes with threaded replies |
| `/api/v1/support/tickets/{ticketReference}/internal-notes/summary` | `GET` | Support Staff / Admin | Retrieves summary statistics (total notes, total replies) |
| `/api/v1/support/tickets/{ticketReference}/internal-notes` | `POST` | Support Staff / Admin | Creates a top-level internal note |
| `/api/v1/support/tickets/{ticketReference}/internal-notes/{noteId}` | `GET` | Support Staff / Admin | Retrieves a specific internal note with replies |
| `/api/v1/support/tickets/{ticketReference}/internal-notes/{noteId}/replies` | `POST` | Support Staff / Admin | Posts a threaded reply to an existing note |

---

### 5. Database Schema & Migration

Migration `V247_1__support_internal_notes_and_collaboration.sql`:

```sql
CREATE TABLE IF NOT EXISTS support_internal_notes (
    id BIGSERIAL PRIMARY KEY,
    note_id VARCHAR(64) NOT NULL UNIQUE,
    ticket_reference VARCHAR(32) NOT NULL,
    author_user_id BIGINT NOT NULL,
    author_name VARCHAR(150) NOT NULL,
    author_email VARCHAR(255) NOT NULL,
    author_role VARCHAR(100) NOT NULL,
    content TEXT NOT NULL,
    note_type VARCHAR(32) NOT NULL DEFAULT 'NOTE',
    parent_note_id BIGINT,
    visibility VARCHAR(32) NOT NULL DEFAULT 'INTERNAL_ONLY',
    company_id VARCHAR(64),
    is_edited BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_sin_parent_note FOREIGN KEY (parent_note_id) REFERENCES support_internal_notes(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_sin_ticket_ref ON support_internal_notes (ticket_reference, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_sin_parent_note ON support_internal_notes (parent_note_id);
CREATE INDEX IF NOT EXISTS idx_sin_author ON support_internal_notes (author_user_id);
CREATE INDEX IF NOT EXISTS idx_sin_company ON support_internal_notes (company_id);
```

---

### 6. User Interface & Operator Experience

1. **Ticket Inspection Drawer Panel:**
   - Adds an amber-bordered container `#panel-internal-notes` clearly labeled:
     `🔒 Internal Notes & Private Collaboration` with an explicit badge `INTERNAL ONLY — HIDDEN FROM CUSTOMER`.
2. **Threaded Discussion View:**
   - Notes display author name, staff role badge, timestamp, and content safely escaped.
   - Replies are indented under their parent note with amber left border and staff badge.
3. **Action Controls:**
   - "↳ Reply in Thread" button toggles a compact reply form under any top-level note.
   - Top-level "Add Internal Note" form with real-time character counter (`0 / 4000`) and loading state on submission.

