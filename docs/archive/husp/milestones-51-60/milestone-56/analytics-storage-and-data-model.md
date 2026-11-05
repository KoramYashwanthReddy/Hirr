# Module 56 — Analytics Storage and Data Model

## 1. Storage Architecture
Analytics data is persisted in dedicated PostgreSQL tables physically decoupled from transactional recruitment entities (`jobs`, `candidates`, `applications`):
- `search_analytics_events`: High-frequency, anonymized interaction events.
- `search_feedback_records`: Low-frequency explicit quality feedback.

```mermaid
erDiagram
    SEARCH_ANALYTICS_EVENTS {
        BIGINT id PK
        VARCHAR event_id UK
        VARCHAR event_type
        VARCHAR domain
        BIGINT tenant_id
        VARCHAR role_category
        VARCHAR session_ref
        INTEGER result_count
        BIGINT latency_ms
        INTEGER applied_filter_count
        BOOLEAN is_zero_result
        BOOLEAN is_refinement
        TIMESTAMP created_at
    }

    SEARCH_FEEDBACK_RECORDS {
        BIGINT id PK
        VARCHAR feedback_id UK
        BIGINT tenant_id
        BIGINT user_id
        VARCHAR role_category
        VARCHAR domain
        VARCHAR category
        VARCHAR session_ref
        VARCHAR search_request_id
        INTEGER rating_score
        TIMESTAMP created_at
    }
```

---

## 2. Indexing Strategy for Performant Aggregations
To prevent reporting queries from imposing table scans or locks on transactional workloads, the following composite indexes are maintained in `schema.sql`:
1. `idx_analytics_tenant_created`: `(tenant_id, created_at)` — Accelerates tenant-scoped time-window aggregations.
2. `idx_analytics_event_type`: `(event_type)` — Optimizes event classification counts.
3. `idx_analytics_zero_result`: `(is_zero_result)` — Fast count of zero-result searches.
4. `idx_feedback_tenant_created`: `(tenant_id, created_at)` — Tenant feedback reporting.
5. `idx_feedback_domain_category`: `(domain, category)` — Domain quality feedback distribution.

