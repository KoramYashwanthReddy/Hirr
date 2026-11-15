# Support Conversation Service & Message Lifecycle Management (Module 36)

## 1. Executive Summary & Purpose

Module 36 introduces the **Customer Support Conversation Service & Message Lifecycle Management** subsystem for HirrApp. It provides an authoritative, auditable, customer-visible messaging channel bound 1:1 to canonical support tickets (`TICK-...`). It enables real-time collaborative communication between authenticated customers (employers/candidates) and support agents, with strict governance boundaries ensuring that internal staff collaboration (Module 34 internal notes and private discussions) never leaks into customer-facing conversations.

---

## 2. Architectural Principles & Invariants

1. **Canonical Ticket Binding (1:1 Invariant)**:
   - Each support conversation is bound exactly 1:1 to a canonical support ticket reference.
   - The conversation identifier follows deterministic naming `CONV-<ticketReference>` (e.g., `CONV-TICK-1001`).
   - Conversations cannot exist as floating threads without an authoritative ticket.
2. **Strict Visibility Partitioning**:
   - `support_messages` rows strictly hold `visibility = 'PUBLIC'`.
   - Internal notes (Module 34 `support_internal_notes`) remain isolated physically and logically; they are never queried, returned, or accessible via `/api/v1/support/tickets/{ref}/conversation/**`.
3. **Authenticated Server-Derived Attribution**:
   - The message sender's userId, email, display name, and sender type (`CUSTOMER`, `AGENT`, `SYSTEM`) are strictly derived on the backend from `SecurityUtils` / Spring Security `Authentication`.
   - Client-supplied sender identity parameters are rejected to prevent identity spoofing or role elevation.
4. **Tenant Scope Enforcement**:
   - Every conversation and message inherits `company_id` from the canonical ticket.
   - Cross-tenant access is blocked via IDOR prevention checks.
5. **Deterministic Ordered Pagination**:
   - Messages are ordered strictly by `(created_at ASC, id ASC)` to ensure stable pagination across identical microsecond timestamps.
6. **Idempotent Dispatch**:
   - Supported via `client_idempotency_key` ensuring duplicate network retries do not create duplicate messages.

---

## 3. Architecture & Data Flow

```mermaid
flowchart TD
    subgraph Frontend Interfaces
        CP["Customer Support Portal\n(/user/help/help.html)"]
        AW["Agent Workspace Drawer\n(/admin/support-tickets/index.html)"]
    end

    subgraph REST API Layer
        CTRL["SupportConversationController\n(/api/v1/support/tickets/{ticketReference}/conversation)"]
    end

    subgraph Service & Security Boundary
        SVC["SupportConversationServiceImpl"]
        SEC["SecurityUtils (Principal Verification)"]
        AUTH["Customer & Agent IDOR Authorization"]
        AUDIT["TicketHistoryService (Activity Audit Trail)"]
    end

    subgraph Data Stores
        SC[("support_conversations (1:1 Ticket)")]
        SM[("support_messages (PUBLIC visibility)")]
        SIN[("support_internal_notes (INTERNAL - Module 34 Isolated)")]
    end

    CP -->|GET /conversation/messages\nPOST /conversation/messages| CTRL
    AW -->|GET /conversation/messages\nPOST /conversation/messages| CTRL
    CTRL --> SEC
    CTRL --> AUTH
    CTRL --> SVC
    SVC --> SC
    SVC --> SM
    SVC -.->|Logs CUSTOMER_MESSAGE_SENT\nor AGENT_REPLY_SENT| AUDIT
    
    SIN -.->|STRICT BARRIER: NEVER ACCESSIBLE VIA CONVERSATION API| CTRL
```

---

## 4. Entity Relational Model

```mermaid
erDiagram
    SUPPORT_TICKETS ||--|| SUPPORT_CONVERSATIONS : "1 : 1 binds"
    SUPPORT_CONVERSATIONS ||--o{ SUPPORT_MESSAGES : "contains 0..*"

    SUPPORT_CONVERSATIONS {
        bigint id PK
        varchar conversation_id UK "CONV-TICK-..."
        varchar ticket_reference UK "TICK-..."
        varchar status "OPEN | CLOSED"
        bigint company_id
        integer message_count
        timestamp last_message_at
        timestamp created_at
        timestamp updated_at
        bigint version
    }

    SUPPORT_MESSAGES {
        bigint id PK
        varchar message_id UK "MSG-..."
        varchar conversation_id FK
        varchar ticket_reference
        bigint sender_user_id
        varchar sender_email
        varchar sender_name
        varchar sender_role
        varchar sender_type "CUSTOMER | AGENT | SYSTEM"
        text content
        varchar visibility "PUBLIC"
        bigint company_id
        boolean is_edited
        timestamp edited_at
        varchar client_idempotency_key
        timestamp created_at
        timestamp updated_at
        bigint version
    }
```

---

## 5. REST API Specifications

| Method | Endpoint | Authorization | Description |
|---|---|---|---|
| `GET` | `/api/v1/support/tickets/{ticketReference}/conversation` | Authenticated Participant / Support Staff | Fetches conversation summary metadata (message count, status, last activity). |
| `GET` | `/api/v1/support/tickets/{ticketReference}/conversation/messages` | Authenticated Participant / Support Staff | Fetches paginated customer-visible messages in deterministic ascending order (`page`, `size`). |
| `POST` | `/api/v1/support/tickets/{ticketReference}/conversation/messages` | Authenticated Participant / Support Staff | Posts a new customer-visible message. Enforces idempotency key and updates conversation metadata. |
| `PATCH` | `/api/v1/support/tickets/{ticketReference}/conversation/messages/{messageId}` | Message Author Only | Updates an existing message content, setting `is_edited = true` and `edited_at = now()`. |

---

## 6. Frontend UI Components

1. **Customer Support Portal (`/user/help/help.html`)**:
   - Customer-visible conversation thread `#hlp-conversation-section` embedded in the Ticket Details modal.
   - Message bubble stream `#hlp-conversation-messages` visually distinguishing Customer (right-aligned, primary blue) vs Agent (left-aligned, neutral slate with verified Agent badge).
   - Real-time composer `#form-customer-post-message` with character counter and send button `#btn-customer-send-message`.
2. **Agent Workspace Drawer (`/admin/support-tickets/index.html`)**:
   - Unified tabbed or stacked panel featuring `#panel-customer-conversation` with prominent green header **"PUBLIC — VISIBLE TO CUSTOMER"**.
   - Visually and structurally partitioned from `#panel-internal-notes` (**"INTERNAL ONLY — HIDDEN FROM CUSTOMER"** in amber), preventing accidental leaks of confidential staff comments.
   - Quick reply composer with customer notification indicators.

---

## 7. Security & Governance Matrix

| Threat Vector | Mitigation Strategy |
|---|---|
| **IDOR / Cross-Customer Access** | Customer tickets are validated against caller user ID / email / tenant ID. Non-owner customers receive `403 Forbidden`. |
| **Identity Spoofing** | Sender attributes are extracted from security context tokens, ignoring client request body parameters. |
| **Internal Note Leakage** | Separate repository/table queries; conversation controllers never interact with or return `support_internal_notes`. |
| **XSS Injection** | Frontend renders message text safely via `textContent` / innerText; sanitized prior to DOM insertion. |
| **Message Tampering** | Only the original message author can edit their own message. Edits are tracked with `isEdited=true` and timestamped. |

