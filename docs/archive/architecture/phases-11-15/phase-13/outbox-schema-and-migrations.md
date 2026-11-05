# Module 13 — Outbox & Consumer Inbox Schemas, Migrations & Data Integrity

## 1. Authoritative Outbox & Inbox Schema Inventory

| Table Name | Service Owner | Migration / Schema File | Primary Purpose |
| :--- | :--- | :--- | :--- |
| `outbox_events` | Core Platform / Recruitment (`hyrrapp`) | [`V63_1__transactional_outbox_and_inbox_hardening.sql`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/db/manual/V63_1__transactional_outbox_and_inbox_hardening.sql), [`V103_1__recruitment_transactional_outbox.sql`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/db/manual/V103_1__recruitment_transactional_outbox.sql) | Authoritative transactional outbox for recruitment, job, application, and billing domain events |
| `outbox_consumer_inbox` | Core Platform Consumers (`hyrrapp`) | [`V63_1__transactional_outbox_and_inbox_hardening.sql`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/db/manual/V63_1__transactional_outbox_and_inbox_hardening.sql), [`V104_1__recruitment_consumer_inbox_and_idempotency.sql`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/db/manual/V104_1__recruitment_consumer_inbox_and_idempotency.sql) | Durable consumer deduplication and per-aggregate ordering table |
| `notification_consumer_inbox` | `hyrrapp-notification-service` | [`V1__notification_service_baseline_schema.sql`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/resources/db/migration/V1__notification_service_baseline_schema.sql), [`schema.sql`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/resources/schema.sql) | Isolated service-owned consumer inbox for `hyrrapp-notification-service` |
| `interview_outbox_events` | `hyrrapp-interview-service` | `services/hyrrapp-interview-service/src/main/resources/schema.sql` | Service-owned transactional outbox for interview scheduling events |
| `messaging_outbox_events` | `hyrrapp-messaging-service` | `services/hyrrapp-messaging-service/src/main/resources/schema.sql` | Service-owned transactional outbox for messaging events |
| `social_outbox_events` | `hyrrapp-social-service` | `services/hyrrapp-social-service/src/main/resources/schema.sql` | Service-owned transactional outbox for social graph events |

---

## 2. Outbox Data Model (`outbox_events` / [`OutboxEvent`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/automation/entity/OutboxEvent.java))

| Column | Type | Nullable | Purpose |
| :--- | :--- | :---: | :--- |
| `id` | `BIGSERIAL PRIMARY KEY` | `NO` | Internal database row surrogate key (distinct from `event_id`) |
| `event_id` | `VARCHAR(255) UNIQUE` | `NO` | Stable logical UUID of the domain event across all retries |
| `event_type` | `VARCHAR(50)` | `NO` | Canonical event type (`EventType`) |
| `event_version` | `INT DEFAULT 1` | `NO` | Schema contract version |
| `aggregate_type` | `VARCHAR(50)` | `NO` | Business aggregate type (e.g., `JOB_APPLICATION`, `HIRING_DECISION`) |
| `aggregate_id` | `BIGINT` | `NO` | Business aggregate identifier used for partition routing |
| `aggregate_version` | `BIGINT` | `YES` | Monotonic per-aggregate sequence number |
| `tenant_id` | `VARCHAR(128)` | `YES` | Multi-tenant isolation identifier |
| `correlation_id` | `VARCHAR(128)` | `YES` | Distributed request correlation ID |
| `causation_id` | `VARCHAR(128)` | `YES` | Upstream command or event causation ID |
| `payload` | `TEXT` | `NO` | Versioned JSON event payload (minimized, no secrets/tokens) |
| `status` | `VARCHAR(30)` | `NO` | `PENDING`, `PROCESSING`, `PROCESSED`, `FAILED`, `DEAD_LETTER` |
| `attempt_count` | `INT DEFAULT 0` | `NO` | Publication attempt counter |
| `available_at` | `TIMESTAMP WITHOUT TIME ZONE` | `NO` | Next eligible poll/retry timestamp |
| `occurred_at` | `TIMESTAMP WITHOUT TIME ZONE` | `NO` | Business event occurrence timestamp |
| `processed_at` | `TIMESTAMP WITHOUT TIME ZONE` | `YES` | Broker acknowledgement completion timestamp |
| `claim_token` | `VARCHAR(64)` | `YES` | Fencing token assigned to the active publisher worker |
| `claim_until` | `TIMESTAMP WITHOUT TIME ZONE` | `YES` | Lease expiration timestamp for crash recovery |
| `failure_reason` | `VARCHAR(1000)` | `YES` | Sanitized diagnostic error summary (truncated to 500 chars) |

---

## 3. Consumer Inbox Data Model (`outbox_consumer_inbox` & `notification_consumer_inbox`)

Mapped by [`ConsumerInboxEntity`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/automation/entity/ConsumerInboxEntity.java) and [`NotificationConsumerInbox`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/entity/NotificationConsumerInbox.java):
- **Concurrency-Safe Uniqueness Constraint**: `UNIQUE (event_id, consumer_name)` (`uk_consumer_inbox_event_consumer` / `uk_notif_inbox_event_consumer`).
- **Lease & Status Columns**: `status` (`PROCESSING`, `PROCESSED`, `RETRY_PENDING`, `DEAD_LETTER`, `QUARANTINED`), `attempt_count`, `processing_started_at`, `processed_at`, `lease_until`, `last_error`.
- **Aggregate Sequencing Columns**: `aggregate_id`, `aggregate_version` indexed by `(consumer_name, aggregate_id, aggregate_version)`.

---

## 4. Index Alignment with Polling, Leasing & Retention Queries

| Index | Table | Columns | Query Supported |
| :--- | :--- | :--- | :--- |
| `idx_outbox_events_status_claim_avail` | `outbox_events` | `(status, claim_until, available_at)` | `findByStatusAndAvailableAtBeforeAndClaimUntilIsNullOrderByAvailableAtAsc` & `findByStatusAndClaimUntilBefore` |
| `idx_outbox_events_agg_ver` | `outbox_events` | `(aggregate_type, aggregate_id, aggregate_version)` | Per-aggregate ordering verification |
| `idx_outbox_events_status_processed` | `outbox_events` | `(status, processed_at)` | `deleteByStatusAndProcessedAtBefore` retention cleanup |
| `idx_notif_inbox_consumer_status` | `notification_consumer_inbox` | `(consumer_name, status)` | Consumer status inspection and lease recovery |
| `idx_notif_inbox_agg_seq` | `notification_consumer_inbox` | `(consumer_name, aggregate_id, aggregate_version)` | `findTopByConsumerNameAndAggregateIdAndStatusOrderByAggregateVersionDesc` |

