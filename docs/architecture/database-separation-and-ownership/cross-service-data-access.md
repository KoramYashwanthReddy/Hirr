# HirrApp Cross-Service Data Access & Consistency Protocols

## 1. Core Principles & Prohibitions

1. **Direct SQL Cross-Writes Are Strictly Forbidden:** Under no circumstances may a service execute `INSERT`, `UPDATE`, or `DELETE` statements against tables owned by another service. Violations throw `UnauthorizedException` and trigger immediate security alerts.
2. **Distributed 2-Phase Commit (2PC) Is Forbidden:** Distributed transactions across microservices introduce cascading locks, latency spikes, and single-point-of-failure fragility. All cross-service operations must use **Saga Orchestration** or **Eventual Consistency**.
3. **No Database Links or Foreign Data Wrappers:** Direct cross-database links (`dblink`, `postgres_fdw`) that bypass the application layer are disallowed.
4. **Decoupled API & Event Contracts:** Cross-service data exchange is conducted strictly via:
   - Synchronous, HMAC-authenticated REST APIs for low-latency queries.
   - Asynchronous Domain Events via the Transactional Outbox pattern for state mutations.

---

## 2. Communication Modes

```mermaid
flowchart LR
    subgraph Synchronous["Synchronous Queries (HMAC Internal API)"]
        Client[Gateway / Monolith] -->|GET /internal/billing/entitlements/{id}| BillingSvc[Billing Service]
        BillingSvc -->|JSON DTO (ApiResponse)| Client
    end

    subgraph Asynchronous["Asynchronous State Transitions (Transactional Outbox)"]
        MonolithApp[Monolith Core] -->|1. Write Business Entity + Outbox Row in same DB Tx| CoreDB[(Core DB)]
        Relay[Outbox Relay Job] -->|2. Poll unpublished events| CoreDB
        Relay -->|3. Dispatch Event Message| NotifSvc[Notification Service]
        NotifSvc -->|4. Deliver Email/SMS & Record Idempotency| NotifDB[(Notification DB)]
    end
```

---

## 3. Approved Synchronous Internal Service Contracts

Internal communication between the Gateway, Monolith, and Extracted Services uses HMAC-SHA256 authenticated REST endpoints with pre-shared keys and 5-minute clock-skew replay defense:

| Consumer | Provider | Endpoint | Method | Authentication | Payload / Purpose |
|---|---|---|---|---|---|
| **Gateway** | Core Backend | `/api/**` | `ANY` | Gateway Header Sanitization | Proxies public candidate, job, and recruiter traffic |
| **Gateway** | Notification | `/api/v1/notifications/**` | `ANY` | Gateway Header Sanitization | Proxies public notification delivery queries |
| **Gateway** | Billing | `/api/v1/billing/**` | `ANY` | Gateway Header Sanitization | Proxies public pricing plan and checkout sessions |
| **Monolith / Core** | Billing | `/internal/billing/entitlements/{companyId}` | `GET` | Cryptographic HMAC (`X-Internal-Signature`) | Resolves active feature quotas (e.g. AI matching, job posting limits) |
| **Monolith / Core** | Notification | `/internal/notification/send` | `POST` | Cryptographic HMAC (`X-Internal-Signature`) | Direct asynchronous delivery trigger for high-priority alerts |

---

## 4. Asynchronous Consistency: Transactional Outbox Pattern

For operations spanning multiple services (e.g. candidate submits application -> recruiter receives notification -> billing updates candidate search quota):

### The Outbox Schema (`V63_1__transactional_outbox_and_inbox_hardening.sql`):
```sql
CREATE TABLE IF NOT EXISTS outbox_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    aggregate_type VARCHAR(100) NOT NULL,
    aggregate_id VARCHAR(100) NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    payload JSONB NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    published_at TIMESTAMP WITHOUT TIME ZONE,
    retry_count INT DEFAULT 0
);
```

### Guarantees:
1. **At-Least-Once Delivery:** The event is written to `outbox_events` within the *same database transaction* as the business entity update. Even if the application crashes or the network fails, the event is permanently recorded in the database.
2. **Idempotent Ingestion:** The receiving service stores incoming event IDs in an `inbox_events` table with a unique constraint, guaranteeing that duplicate deliveries are safely ignored without dual-processing.

---

## 5. Transitional Cross-Domain Read Access

During the ongoing extraction from the modular monolith, certain queries require joined data (e.g. displaying candidate profile information alongside a job application):

1. **Soft Foreign Keys:** Store `user_id` on the `job_applications` table.
2. **Read-Side Data Enrichment:**
   - In the monolith: Read models join `users` and `job_applications` read-only.
   - Across microservices: The consumer fetches the primary record and enriches it via an internal batch API call (`GET /internal/users/batch?ids=...`).
3. **Data Duplication Policy:** Critical immutable snapshots (e.g. candidate name and email at the time of application submission, employer invoice billing address at the time of purchase) are copied into snapshot fields (`snapshot_json`) on the consumer entity. This eliminates runtime lookups and preserves legal audit integrity.
