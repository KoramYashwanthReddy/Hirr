# Architecture Specification: Customer Support Ticket Tracking, Search, Filtering & Conversation History (Module 28)

## 1. Executive Summary

Module 28 implements **Customer Ticket Tracking, Search, Filtering & Conversation History** for the HirrApp Enterprise Support System. It enables candidate and customer users to seamlessly monitor their active and historical support requests, perform performant case-insensitive substring searches across ticket metadata, filter across lifecycle statuses and priorities, navigate paginated result sets with stable sorting, and inspect auditable timeline records with conversation-history readiness.

---

## 2. Architectural Policies & Invariants

### 2.1 Search Policy
- **Matching Model:** Case-insensitive substring matching.
- **Search Scope:**
  - `publicReference` (e.g. `HIRR-00101`)
  - `subject`
  - `description`
  - `categoryName`
- **Internal Exclusions:**
  - Internal agent triage notes, root-cause diagnostic fields, and security investigation annotations are excluded from customer visibility.
  - Queries are capped at 100 characters to prevent regex/string scanning degradation.

### 2.2 Filtering Policy
- **Attributes Supported:**
  - `status`: Lifecycle state (`OPEN`, `IN_PROGRESS`, `WAITING_FOR_CUSTOMER`, `RESOLVED`, `CLOSED`).
  - `priority`: Ticket priority (`LOW`, `MEDIUM`, `HIGH`, `URGENT`, `CRITICAL`).
  - `category`: Category name substring or exact match.
  - `companyId`: Tenant scope filter (if scoped to organization).
  - `dateFrom` and `dateTo`: Temporal range against `createdAt`.
- **Combination Strategy:** Pure conjunctive (`AND`) evaluation across all supplied filter parameters.

### 2.3 Stable Sorting & Pagination Policy
- **Default Ordering:** Deterministic stable sort by `updatedAt DESC, id DESC`.
- **Configurable Sort Fields:** `updatedAt`, `createdAt`, `priority`, and `status` in either `ASC` or `DESC` order.
- **Page Limits:** Page index is zero-based (`page >= 0`), and page size is bounded between 1 and 100 items (default: 10).

### 2.4 Conversation History & Timeline Integration
- **Boundary with Future Messaging (Module 36):**
  - No synthetic external messaging broker or mock chat database is introduced ahead of Phase 8 (Module 36).
  - The customer ticket timeline renders verified chronological records composed of customer-visible ticket lifecycle events (`CustomerVisibleActivityDto`), status updates, and official resolution summaries from Module 25.
  - If a ticket is unresolved, `conversationStatus` defaults to `ACTIVE`; if resolved or closed, it defaults to `RESOLVED` / `CLOSED`.

---

## 3. API Contract Specifications

### 3.1 Search & Filter Tickets
- **Route:** `GET /api/v1/support/customer/tickets/search`
- **Parameters:**
  - `query` (string, optional)
  - `status` (string, optional)
  - `category` (string, optional)
  - `priority` (string, optional)
  - `companyId` (string, optional)
  - `dateFrom` (ISO-8601 string, optional)
  - `dateTo` (ISO-8601 string, optional)
  - `sortField` (string, optional, default: `updatedAt`)
  - `sortDirection` (string, optional, default: `DESC`)
  - `page` (int, default: 0)
  - `size` (int, default: 10)
- **Response:** `TicketPageResponse<CustomerDashboardTicketDto>`

### 3.2 Ticket Timeline & Conversation History
- **Route:** `GET /api/v1/support/customer/tickets/{reference}/timeline`
- **Response:** `CustomerTicketTimelineResponse`
  - `publicReference`, `ticketId`, `subject`, `status`, `priority`, `categoryName`, `companyId`
  - `resolutionSummary`
  - `events`: Array of `CustomerTicketTimelineEventDto` (`summary`, `details`, `actorRole`, `eventType`, `occurredAt`)
  - `conversationStatus`: `ACTIVE`, `RESOLVED`, or `CLOSED`

---

## 4. Frontend Architecture
- **Vanilla ES6 Modules & Semantic UI:**
  - Integrated into `frontend/app/user/help/help.html` and `frontend/app/user/help/help.js`.
  - Added dedicated Ticket Search Toolbar with responsive keyword input, priority dropdown, sort selector, Filter and Reset buttons.
  - Added pagination controls with Previous/Next buttons and page count indicator.
  - Added full timeline modal displaying ticket status, priority, resolution block, and event stream.

