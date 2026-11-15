# Module 39: Saved Replies, Response Templates & Contextual Communication — Acceptance Checklist

## 1. Governance & Roadmapping
- [x] Phase 8 (Conversation & Attachment Services), Module 4 of 5 (Module 39 of 120).
- [x] Strict Module 39 boundary preserved — Module 40 is NOT started.
- [x] Core invariant: *Draft-only guarantee* (never auto-sends messages; requires explicit agent review and dispatch).
- [x] Machine-readable architecture catalog created at `src/main/resources/architecture/support-saved-replies-catalog.json`.

## 2. Database & Data Modeling
- [x] Migration script `src/main/resources/db/manual/V252_1__support_saved_replies_and_templates.sql` created.
- [x] Schema parity in `src/main/resources/db/schema.sql` maintained.
- [x] Primary table `support_saved_replies` created with unique index on `template_id`.
- [x] Favorites table `support_saved_reply_favorites` created with unique constraint on `(template_id, user_id)`.
- [x] Indexes on `visibility_scope`, `creator_user_id`, `category`, and `status`.
- [x] 5 seed templates populated covering customer greetings, troubleshooting, resolutions, escalation handoffs, and billing records.

## 3. Backend Implementation
- [x] Domain entity `SupportSavedReplyEntity` with `@Version` optimistic locking.
- [x] Domain entity `SupportSavedReplyFavoriteEntity`.
- [x] Repositories `SupportSavedReplyRepository` and `SupportSavedReplyFavoriteRepository`.
- [x] Allowlisted `ContextualPlaceholderEngine` and implementation:
  - [x] Regex placeholder pattern `\{\{([a-zA-Z0-9_.]+)\}\}`.
  - [x] Approved tokens: `{{ticket.reference}}`, `{{ticket.subject}}`, `{{ticket.title}}`, `{{ticket.status}}`, `{{ticket.priority}}`, `{{ticket.category}}`, `{{ticket.queue}}`, `{{requester.name}}`, `{{requester.firstName}}`, `{{requester.email}}`, `{{agent.name}}`, `{{agent.firstName}}`, `{{agent.email}}`, `{{company.name}}`.
  - [x] Safe conversational fallbacks when context is null.
  - [x] Strict validation rejecting unapproved tokens and injection attacks.
- [x] Service layer `SupportSavedReplyService` and `SupportSavedReplyServiceImpl`:
  - [x] Full CRUD operations.
  - [x] Multi-tenancy and Anti-IDOR scoping (`PERSONAL`, `TEAM`, `COMPANY`, `GLOBAL`).
  - [x] Communication context compatibility checks (`CUSTOMER_REPLY` vs `INTERNAL_NOTE`).
  - [x] User-isolated favorite toggling.
  - [x] Asynchronous template usage tracking.
- [x] REST Controller `SupportSavedReplyController`:
  - [x] `GET /api/v1/support/saved-replies`
  - [x] `GET /api/v1/support/saved-replies/{templateId}`
  - [x] `POST /api/v1/support/saved-replies`
  - [x] `PUT /api/v1/support/saved-replies/{templateId}`
  - [x] `POST /api/v1/support/saved-replies/{templateId}/archive`
  - [x] `POST /api/v1/support/saved-replies/{templateId}/restore`
  - [x] `POST /api/v1/support/saved-replies/{templateId}/preview`
  - [x] `POST /api/v1/support/saved-replies/{templateId}/favorite`
  - [x] `POST /api/v1/support/saved-replies/{templateId}/use`
  - [x] Role-based access control with `@PreAuthorize`.

## 4. Frontend Integration
- [x] API Client (`frontend/app/admin/support-tickets/api.js`):
  - [x] `fetchSavedReplies`
  - [x] `fetchSavedReplyById`
  - [x] `createSavedReply`
  - [x] `updateSavedReply`
  - [x] `archiveSavedReply`
  - [x] `restoreSavedReply`
  - [x] `previewSavedReply`
  - [x] `toggleSavedReplyFavorite`
  - [x] `recordSavedReplyUsage`
- [x] Workspace Navigation (`frontend/app/admin/support-tickets/index.html`):
  - [x] Navigation tab `Saved Replies & Response Templates`.
  - [x] Management library tab `tab-saved-replies` with search, category, scope, and context filters.
  - [x] Customer reply composer quick-insert button `⚡ Insert Saved Reply` with draft-only indicator.
  - [x] Internal note composer quick-insert button `⚡ Insert Note Template`.
  - [x] Template create/edit modal `modal-saved-reply-editor` with placeholder chip injection.
  - [x] Template selector & live preview modal `modal-saved-replies-picker`.
- [x] Client Logic (`frontend/app/admin/support-tickets/script.js`):
  - [x] Filter handling and table pagination.
  - [x] Context-aware template filtering (hiding internal note templates from customer reply picker).
  - [x] Server-driven preview resolution with authoritative ticket context.
  - [x] Safe draft insertion into composers (preserving existing text, updating character counters).

## 5. Verification & Test Suite Parity
- [x] Contextual placeholder engine tests (`ContextualPlaceholderEngineTest.java`).
- [x] Saved reply service tests with anti-IDOR, scoping, and lifecycle verification (`SupportSavedReplyServiceTest.java`).
- [x] Saved reply controller REST API contract tests (`SupportSavedReplyControllerTest.java`).
- [x] Frontend governance and invariant tests (`support-saved-reply-governance.test.mjs` - 22/22 passing).
- [x] Regression testing of existing support frontend suites (all 13 suites passing).

