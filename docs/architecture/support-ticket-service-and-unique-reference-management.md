# Module 21: Support Ticket Service & Unique Ticket Reference Management

## 1. Architectural Overview

Module 21 inaugurates **Phase 5 (Ticket Lifecycle & Interaction Management)** of HirrApp's 120-module Enterprise Support System roadmap.

Its primary mandate is to establish the canonical ticket ingestion and public reference architecture for enterprise support tickets, delivering:
1. **Canonical Ticket Entity & Database Schema**: Stable internal serial identifiers (`id BIGSERIAL`), immutable public references (`public_reference VARCHAR(32) UNIQUE`), server-derived requester identity, company tenant isolation boundaries, and default `OPEN` lifecycle state.
2. **Collision-Resistant Unique Public References**: Algorithmic generation format `HIRR-XXXXXXXX` employing a 32-character unambiguous alphanumeric alphabet (`23456789ABCDEFGHJKLMNPQRSTUVWXYZ`), cryptographic pseudo-randomness (`SecureRandom`), database-backed uniqueness enforcement, and bounded collision retries (`MAX_RETRIES = 5`).
3. **Anti-IDOR Authorization Boundaries**: Requesters are strictly confined to tickets they created. Any cross-tenant or unauthorized ticket retrieval attempt fails closed with a generic `404 Not Found` (`ResourceNotFoundException`), preventing attacker enumeration of valid reference IDs.
4. **Multi-Tenant Scope Integration**: Seamless alignment with Module 20 tenant boundary controls, segregating personal support requests from enterprise company tickets (`company_id`).
5. **Auditing & Immutable Reference Guarantee**: Full lifecycle audit trail capturing creation, retrieval successes, and blocked IDOR attempts.

---

## 2. Public Reference Generation Invariants

| Attribute | Specification | Rationale |
| :--- | :--- | :--- |
| **Prefix** | `HIRR-` | Distinct namespace identifier distinguishing HirrApp support references from external tracking codes. |
| **Random Segment** | 8 Characters | $32^8 \approx 1.099 \times 10^{12}$ distinct combinations, guaranteeing near-zero collision probability across millions of tickets. |
| **Alphabet** | `23456789ABCDEFGHJKLMNPQRSTUVWXYZ` | Excludes visually ambiguous characters (`0`, `O`, `1`, `I`) to prevent transcription errors during telephone or manual support triage. |
| **Entropy Source** | `java.security.SecureRandom` | Cryptographically unpredictable token generation preventing sequential or pattern guessing attacks. |
| **Collision Handling** | Database `UNIQUE` constraint + bounded retry loop (5 attempts) | Guarantees atomic database uniqueness while ensuring application resilience under high concurrency. |
| **Immutability** | Strictly immutable once assigned | Reference never mutates across lifecycle state transitions (OPEN, RESOLVED, etc.). |

---

## 3. Database Schema

### Table: `support_tickets`
- `id`: `BIGSERIAL PRIMARY KEY` (Internal physical ID)
- `public_reference`: `VARCHAR(32) NOT NULL` (Unique index: `idx_st_public_ref`)
- `requester_user_id`: `BIGINT NOT NULL` (Foreign user ID)
- `requester_email`: `VARCHAR(128) NOT NULL`
- `requester_name`: `VARCHAR(128)`
- `company_id`: `VARCHAR(64)` (Nullable for personal tickets)
- `subject`: `VARCHAR(255) NOT NULL`
- `description`: `TEXT NOT NULL`
- `status`: `VARCHAR(32) NOT NULL DEFAULT 'OPEN'`
- `priority`: `VARCHAR(32) NOT NULL DEFAULT 'NORMAL'`
- `channel`: `VARCHAR(32) NOT NULL DEFAULT 'WEB_PORTAL'`
- `created_at`: `TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP`
- `updated_at`: `TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP`
- `version`: `BIGINT NOT NULL DEFAULT 0`

### Table: `support_ticket_audits`
- `id`: `BIGSERIAL PRIMARY KEY`
- `audit_id`: `VARCHAR(64) NOT NULL UNIQUE`
- `ticket_id`: `BIGINT`
- `public_reference`: `VARCHAR(32) NOT NULL`
- `actor_user_id`: `BIGINT NOT NULL`
- `actor_email`: `VARCHAR(128) NOT NULL`
- `action`: `VARCHAR(32) NOT NULL`
- `outcome`: `VARCHAR(16) NOT NULL DEFAULT 'SUCCESS'`
- `details`: `TEXT`
- `client_ip`: `VARCHAR(45) NOT NULL DEFAULT '127.0.0.1'`
- `timestamp`: `TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP`

---

## 4. API Endpoints

| Method | Endpoint | Access Role | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/support/tickets/summary` | `ADMIN`, `SUPER_ADMIN` | Summary metrics, collision retry counters, and reference policies. |
| `POST` | `/api/v1/support/tickets` | `AUTHENTICATED` | Ingests new support ticket; derives requester from JWT authentication. |
| `GET` | `/api/v1/support/tickets/{reference}` | `AUTHENTICATED` | Retrieves ticket with Anti-IDOR ownership and company scope verification. |
| `GET` | `/api/v1/support/tickets` | `AUTHENTICATED` | Paginated ticket retrieval for current authenticated requester. |
| `GET` | `/api/v1/support/tickets/agent` | `ADMIN`, `SUPER_ADMIN` | Support agent queue filtered by company scope and ticket status. |
| `GET` | `/api/v1/support/tickets/audits` | `ADMIN`, `SUPER_ADMIN` | Comprehensive audit trail of ticket operations. |

