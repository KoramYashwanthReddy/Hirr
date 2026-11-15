# Module 39: Saved Replies, Response Templates & Contextual Communication

## 1. Executive Summary & Domain Scope

**Module 39 — Saved Replies, Response Templates & Contextual Communication** is the 4th module of Phase 8 (*Conversation & Attachment Services*) and Module 39 of the 120-module HirrApp enterprise architecture roadmap.

The module provides support specialists, supervisors, and administrators with a centralized, governed repository of reusable response templates and private internal note templates. It eliminates repetitive typing, standardizes enterprise communications, and accelerates customer inquiry resolution while enforcing strict contextual, tenancy, and security boundaries.

### 1.1 Core Architectural Invariant

> **THE DRAFT-ONLY GUARANTEE**:
> *A saved reply is a reusable draft — not an instruction to send a message.*
>
> Selecting, previewing, or inserting a saved reply template **NEVER** mutates ticket status, creates a message in `support_messages`, or dispatches an external communication. Every customer-visible message continues through the established human review and explicit submission workflow of Module 36 (*Support Conversation Service & Message Lifecycle Management*). Every internal note template continues through Module 34 (*Internal Notes & Controlled Case Collaboration*).

---

## 2. Architecture & Design Principles

```mermaid
flowchart TD
    Agent([Support Agent Console]) -->|1. Request Templates| Ctrl[SupportSavedReplyController]
    Ctrl -->|2. Authorize & Filter| Svc[SupportSavedReplyService]
    Svc -->|3. Query Accessible| Repo[(support_saved_replies Table)]
    
    Agent -->|4. Request Resolved Preview| Ctrl
    Ctrl -->|5. Lookup Context| Svc
    Svc -->|6. Fetch Ticket| TktSvc[SupportTicketService]
    Svc -->|7. Authoritative Placeholders| Engine[ContextualPlaceholderEngine]
    Engine -->|8. Safe Token Substitution| Svc
    Svc -->|9. Rendered Draft Preview| Agent
    
    Agent -->|10. Insert Draft into Composer| Composer[Textarea Composer]
    Composer -->|11. Human Review & Explicit Send| Module36[Module 36 / Module 34 Endpoint]
```

### 2.1 Allowlisted Placeholder Engine

Contextual interpolation is governed by `ContextualPlaceholderEngine`. Only explicitly allowlisted tokens are resolved:

| Placeholder Token | Authoritative Source | Description | Fallback Default |
|---|---|---|---|
| `{{ticket.reference}}` | `TicketDto.publicReference` | Public ticket reference code | `this case` |
| `{{ticket.subject}}` / `{{ticket.title}}` | `TicketDto.subject` | Authoritative title/subject | `your inquiry` |
| `{{ticket.status}}` | `TicketDto.status` | Current lifecycle status | `OPEN` |
| `{{ticket.priority}}` | `TicketDto.priority` | Operational priority | `NORMAL` |
| `{{ticket.category}}` | `TicketDto.categoryName` | Support category | `General` |
| `{{ticket.queue}}` | `TicketDto.assignedQueueName` | Support intake queue | `Support Queue` |
| `{{requester.name}}` | `TicketDto.requesterName` | Requester full display name | `Customer` |
| `{{requester.firstName}}` | Extracted from `requesterName` | Requester first name | `there` |
| `{{requester.email}}` | `TicketDto.requesterEmail` | Requester contact email | `your registered email` |
| `{{agent.name}}` | `UserPrincipal.displayName` | Responding agent full name | `Support Team` |
| `{{agent.firstName}}` | Extracted from `agent.displayName` | Responding agent first name | `Agent` |
| `{{agent.email}}` | `UserPrincipal.email` | Responding agent email | `support@hirrapp.com` |
| `{{company.name}}` | `TicketDto.companyId` | HirrApp or enterprise company | `HirrApp` |

#### Security Boundary
- **Arbitrary Expression Rejection**: SpEL (`#{...}`), Spring EL, and unknown tokens (`{{user.password}}`, `{{system.env}}`) are strictly rejected during template creation and validation (`BadRequestException`).
- **Null Safety**: Placeholders never render raw `"null"` strings. Safe, conversational fallbacks are supplied automatically.
- **Backend Authoritative**: All placeholder resolutions occur on the server against verified database ticket records. Client-provided token overrides are completely ignored.

---

## 3. Visibility Scopes & Multi-Tenancy

Every saved reply has an explicit visibility scope:

1. **`PERSONAL`**: Accessible solely by the creator agent (`creator_user_id`). Another agent attempting direct access or preview receives `404 ResourceNotFoundException` (anti-enumeration).
2. **`TEAM`**: Accessible to members of the specific support team (`team_id`).
3. **`COMPANY`**: Accessible across all agents assigned to the tenant company (`company_id`).
4. **`GLOBAL`**: Standard enterprise templates seeded by system administrators, accessible across companies for generic customer service interactions.

---

## 4. Communication Context Enforcement

To prevent accidental data leakage or awkward customer interactions, templates are strictly segregated by communication context:

- **`CUSTOMER_REPLY`**: Phrased for external communication, polite greetings, customer troubleshooting, resolution confirmations. Excluded from internal notes.
- **`INTERNAL_NOTE`**: Operational templates formatted for engineering handoffs, billing audit notes, escalation diagnostics. **Strictly flagged as incompatible and filtered out of customer-visible reply composers.**
- **`BOTH`**: Universal templates applicable in either context.

---

## 5. Database Schema & Migration

Migration `V252_1__support_saved_replies_and_templates.sql` defines:

```sql
CREATE TABLE IF NOT EXISTS support_saved_replies (
    id BIGSERIAL PRIMARY KEY,
    template_id VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(255),
    category VARCHAR(64) NOT NULL DEFAULT 'GENERAL',
    body TEXT NOT NULL,
    communication_context VARCHAR(32) NOT NULL DEFAULT 'CUSTOMER_REPLY',
    visibility_scope VARCHAR(32) NOT NULL DEFAULT 'COMPANY',
    company_id VARCHAR(64) NOT NULL DEFAULT 'GLOBAL',
    team_id VARCHAR(64),
    creator_user_id BIGINT,
    creator_name VARCHAR(150),
    creator_email VARCHAR(150),
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    usage_count INT NOT NULL DEFAULT 0,
    tags TEXT,
    version INT NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS support_saved_reply_favorites (
    id BIGSERIAL PRIMARY KEY,
    template_id VARCHAR(64) NOT NULL,
    user_id BIGINT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_ssr_fav_user UNIQUE (template_id, user_id)
);
```

---

## 6. REST API Endpoints

All endpoints are rooted under `/api/v1/support/saved-replies` and require `ROLE_SUPPORT_AGENT`, `ROLE_SUPPORT_SUPERVISOR`, `ROLE_SUPPORT_ADMIN`, or `ROLE_ADMIN`:

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/v1/support/saved-replies` | Lists accessible saved replies with search, category, scope, context filters and pagination. |
| `GET` | `/api/v1/support/saved-replies/{templateId}` | Retrieves a single saved reply with anti-IDOR visibility check. |
| `POST` | `/api/v1/support/saved-replies` | Creates a new saved reply with placeholder syntax validation. |
| `PUT` | `/api/v1/support/saved-replies/{templateId}` | Updates an existing saved reply with optimistic locking (`version`). |
| `POST` | `/api/v1/support/saved-replies/{templateId}/archive` | Soft-archives a template, removing it from active selection. |
| `POST` | `/api/v1/support/saved-replies/{templateId}/restore` | Restores an archived template to `ACTIVE` state. |
| `POST` | `/api/v1/support/saved-replies/{templateId}/preview` | Dynamically resolves placeholders against ticket and agent context without creating any messages. |
| `POST` | `/api/v1/support/saved-replies/{templateId}/favorite` | Toggles favorite status for the authenticated user. |
| `POST` | `/api/v1/support/saved-replies/{templateId}/use` | Asynchronously increments usage count upon draft insertion. |

