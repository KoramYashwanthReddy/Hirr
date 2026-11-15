# Module 36 — Acceptance Checklist: Support Conversation Service & Message Lifecycle Management

## 1. Architectural & Database Integrity

- [x] **Canonical Ticket Binding (1:1 Invariant)**: Every conversation is strictly bound 1:1 to a canonical support ticket (`TICK-...`) via unique constraint `uk_sc_ticket_ref`.
- [x] **Database Migration**: `V249_1__support_conversation_and_message_lifecycle.sql` creates `support_conversations` and `support_messages` tables with appropriate constraints, default status, and indexes.
- [x] **Schema Parity**: Appended canonical DDL directly into `src/main/resources/db/schema.sql`.
- [x] **Architectural Catalog**: Created and verified `src/main/resources/architecture/support-conversation-message-lifecycle-catalog.json` with seed conversations and invariant rules.
- [x] **Physical Partitioning from Module 34**: Customer-visible messages are stored in `support_messages` with `visibility = 'PUBLIC'`. Internal notes remain in `support_internal_notes`. No cross-table contamination exists.

---

## 2. Backend Domain & REST APIs

- [x] **Entity Models**: `SupportConversationEntity.java` and `SupportMessageEntity.java` implemented with optimistic locking (`@Version`), audit timestamps (`@CreatedDate`, `@LastModifiedDate`), and JPA lifecycle annotations.
- [x] **Data Transfer Objects**: `SupportConversationDto`, `SupportMessageDto`, `CreateSupportMessageRequest`, `SupportMessagePageResponse` cleanly encapsulate data with validation annotations (`@NotBlank`, `@Size`).
- [x] **Repository Layer**: `SupportConversationRepository` and `SupportMessageRepository` with deterministic ordered pagination `findByConversationIdOrderByCreatedAtAscIdAsc`.
- [x] **Service Layer Implementation**: `SupportConversationServiceImpl` implements idempotent message creation, message count tracking, customer vs agent sender type derivation, timeline activity logging (`CUSTOMER_MESSAGE_SENT`, `AGENT_REPLY_SENT`), and author-only message editing.
- [x] **REST Controller**: `SupportConversationController` exposes:
  - `GET /api/v1/support/tickets/{ticketReference}/conversation`
  - `GET /api/v1/support/tickets/{ticketReference}/conversation/messages`
  - `POST /api/v1/support/tickets/{ticketReference}/conversation/messages`
  - `PATCH /api/v1/support/tickets/{ticketReference}/conversation/messages/{messageId}`
- [x] **Security & Anti-IDOR**: Enforces role and ticket owner isolation. Blocks customers from viewing or posting to other customers' tickets.

---

## 3. Frontend Customer & Agent Interfaces

- [x] **Customer Portal Client (`customer-support-portal.api.js`)**: Exports `fetchTicketConversation`, `fetchTicketMessages`, `postTicketMessage`, `editTicketMessage`.
- [x] **Customer Portal UI (`help.html` & `help.js`)**:
  - Embedded conversation viewer `#hlp-conversation-section` inside ticket details modal.
  - Message bubble stream `#hlp-conversation-messages` distinguishing Customer vs Agent messages.
  - Message composer `#form-customer-post-message` with live input validation and send button `#btn-customer-send-message`.
- [x] **Agent Workspace Client (`admin/support-tickets/api.js`)**: Exports ticket conversation APIs for support staff.
- [x] **Agent Workspace UI (`admin/support-tickets/index.html` & `script.js`)**:
  - Dedicated `#panel-customer-conversation` panel prominently marked **"PUBLIC — VISIBLE TO CUSTOMER"**.
  - Visible separation from `#panel-internal-notes` (**"INTERNAL ONLY — HIDDEN FROM CUSTOMER"**).
  - Agent message posting integrated into drawer actions with real-time refresh.

---

## 4. Automated Testing & Verification

- [x] **Backend Service Tests (`SupportConversationServiceTest.java`)**:
  - `testInitializeConversationForTicket`
  - `testCustomerPostsMessage`
  - `testAgentPostsReply`
  - `testIdempotentMessageSubmission`
  - `testMessagePaginationAscending`
  - `testEditOwnMessageSuccess`
  - `testEditMessageForbiddenForDifferentUser`
- [x] **Backend Controller Tests (`SupportConversationControllerTest.java`)**:
  - `testGetConversationMetadata`
  - `testGetMessagesPaginated`
  - `testPostMessage`
  - `testEditMessage`
- [x] **Backend Security & Anti-Leakage Tests (`CustomerConversationIsolationAndLeakageTest.java`)**:
  - `testCrossCustomerTicketAccessForbidden`
  - `testInternalNotesDoNotLeakIntoCustomerMessages`
  - `testSenderIdentityCannotBeSpoofedByClient`
- [x] **Frontend Unit & Governance Tests (`support-conversation-lifecycle-governance.test.mjs`)**:
  - 13 test suites covering API exports, public vs internal DOM partitioning, XSS sanitization, idempotent submission, and sender attribution.
- [x] **Frontend Support Suite Regression**: All 7 suites (91 tests) passing.

---

## 5. Scope Boundary Compliance

- [x] **Module 36 Scope Honored**: Focuses strictly on conversation and message lifecycle management.
- [x] **Module 37 Deferred**: Secure attachment service, file uploads, S3 storage, virus scanning, and download tokens have NOT been implemented or modified.
- [x] **Canonical Ticket Authority**: Support ticket remains the source of truth for priority, queue, status, and assignment.

