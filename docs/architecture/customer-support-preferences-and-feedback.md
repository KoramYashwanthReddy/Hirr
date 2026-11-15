# Customer Support Preferences, Feedback & Satisfaction Experience Architecture

## 1. Domain Overview & Roadmap Context

**Module 30** completes **Phase 6: Customer Support Experience** of the frozen 120-module HirrApp Enterprise Support System.

This module introduces two complementary domain capabilities:
1. **Customer Support Communication Preferences**: Allows customers to control their support notifications (email, in-app portal alerts, feedback invitations) and select their preferred communication channel (`IN_APP` vs `EMAIL`), while enforcing the strict architectural invariant that mandatory security and account integrity alerts cannot be opted out.
2. **Structured Customer Satisfaction (CSAT) Feedback**: Enables customers to rate their support experience on a 1–5 scale with optional categorization and qualitative comments once a ticket is in a terminal or resolved state (`RESOLVED` or `CLOSED`), preserving strict separation of concerns from Module 29 resolution confirmation.

---

## 2. Core Architectural & Security Invariants

1. **Decoupled Feedback & Lifecycle Separation**:
   - Submitting satisfaction feedback or CSAT ratings never modifies ticket status, resolution state, or SLA timers.
   - Module 29 resolution confirmation ("Did this solve your problem?") remains completely separate from Module 30 satisfaction feedback ("How was the service?").
2. **Server-Enforced Eligibility**:
   - Feedback is strictly limited to tickets in `RESOLVED` or `CLOSED` states. Active tickets in `OPEN`, `WAITING_FOR_CUSTOMER`, or `IN_PROGRESS` reject feedback submissions with explanatory validation errors.
3. **Strict Anti-IDOR Requester Authorization**:
   - Only the verified ticket requester or authorized support representative can submit or retrieve satisfaction feedback. Cross-tenant or unauthorized user submissions are rejected with 403 Forbidden.
4. **Single-Submission & Idempotency Guarantee**:
   - Exactly one feedback record is permitted per ticket interaction. Re-submitting feedback for an already-reviewed ticket is rejected with 409 Conflict / duplicate resource exception.
   - Support for `idempotencyKey` prevents duplicate creation during network retries.
5. **Mandatory Governance Notice Invariant**:
   - Critical security notifications, password resets, and account billing governance alerts cannot be disabled via customer support communication preferences.

---

## 3. Data Model & Migration Specifications

Migration file: `src/main/resources/db/manual/V243_1__customer_support_preferences_feedback_and_satisfaction.sql`

### 3.1 `customer_support_preferences`
| Column Name | Type | Constraints / Defaults | Description |
|---|---|---|---|
| `user_id` | BIGINT | PRIMARY KEY, REFERENCES users(id) ON DELETE CASCADE | Associated user account |
| `email_notifications_enabled` | BOOLEAN | NOT NULL DEFAULT TRUE | Support status updates via registered email |
| `in_app_notifications_enabled` | BOOLEAN | NOT NULL DEFAULT TRUE | In-app dashboard notifications |
| `feedback_invitations_enabled` | BOOLEAN | NOT NULL DEFAULT TRUE | Post-resolution feedback invitations |
| `preferred_channel` | VARCHAR(32) | NOT NULL DEFAULT 'IN_APP' | Primary channel (`IN_APP` or `EMAIL`) |
| `created_at` | TIMESTAMP | NOT NULL DEFAULT CURRENT_TIMESTAMP | Initial preference record creation |
| `updated_at` | TIMESTAMP | NOT NULL DEFAULT CURRENT_TIMESTAMP | Last updated timestamp |

### 3.2 `support_ticket_feedback`
| Column Name | Type | Constraints / Defaults | Description |
|---|---|---|---|
| `id` | BIGSERIAL | PRIMARY KEY | Internal surrogate sequence |
| `feedback_id` | VARCHAR(64) | NOT NULL UNIQUE | Canonical public feedback identifier (`FB-HIRR-...`) |
| `ticket_id` | BIGINT | NOT NULL, REFERENCES support_tickets(id) ON DELETE CASCADE | Target support ticket |
| `public_reference` | VARCHAR(32) | NOT NULL | Public ticket reference |
| `requester_user_id` | BIGINT | NOT NULL | Verified requester ID |
| `requester_email` | VARCHAR(128) | NOT NULL | Verified requester email |
| `requester_name` | VARCHAR(128) | NULL | Customer display name |
| `rating` | INT | NOT NULL CHECK (rating >= 1 AND rating <= 5) | Numerical CSAT rating (1 to 5) |
| `feedback_category` | VARCHAR(64) | NULL | Category tag (`RESOLUTION_QUALITY`, etc.) |
| `comment` | TEXT | NULL (max 1000 characters) | Qualitative feedback commentary |
| `created_at` | TIMESTAMP | NOT NULL DEFAULT CURRENT_TIMESTAMP | Feedback submission timestamp |
| **Constraint** | UNIQUE | `(ticket_id, requester_user_id)` | Single submission per ticket |

---

## 4. REST API Endpoints

| HTTP Method | Route | Authorization | Description |
|---|---|---|---|
| `GET` | `/api/v1/support/preferences` | Authenticated | Retrieve authenticated user's support communication preferences |
| `PUT` | `/api/v1/support/preferences` | Authenticated | Update authenticated user's support communication preferences |
| `GET` | `/api/v1/support/tickets/{reference}/feedback/eligibility` | Authenticated | Check if user is eligible to rate this ticket |
| `POST` | `/api/v1/support/tickets/{reference}/feedback` | Authenticated (Requester) | Submit structured 1-5 satisfaction rating and optional comment |
| `GET` | `/api/v1/support/tickets/{reference}/feedback` | Authenticated (Requester / Agent) | Retrieve recorded feedback for the ticket |

---

## 5. Audit Timeline Integration

Submitting feedback emits an append-only timeline activity into Module 25 `TicketHistoryService`:
- **Activity Type**: `FEEDBACK_SUBMITTED`
- **Summary**: `Customer satisfaction feedback submitted: {rating}/5 ({ratingLabel})`
- **Visibility**: `CUSTOMER_VISIBLE`
- **Actor Type**: `CUSTOMER`

