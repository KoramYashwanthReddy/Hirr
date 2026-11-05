# Module 32: Database Migrations & Cache Strategy

## 1. PostgreSQL Schema Design & Safety Rules

Module 32 introduces migration `V130_1__recommendation_governance_and_quality.sql` located under `src/main/resources/db/manual/`.

### Strict Database Safety Rules
- **Port Preservation**: Strictly preserves PostgreSQL port `5432`. No alternate ports or connection overrides.
- **Non-Destructive**: Uses `CREATE TABLE IF NOT EXISTS` and `CREATE INDEX IF NOT EXISTS`. No table drops, truncations, or column deletes.
- **Referential Integrity**: Stores tenant references (`tenant_id`, `company_id`) and execution tokens (`evaluation_id`, `finding_id`, `assessment_id`).

```mermaid
erDiagram
    RECOMMENDATION_EVALUATION_RUNS ||--o{ RECOMMENDATION_GOVERNANCE_FINDINGS : generates
    RECOMMENDATION_EVALUATION_RUNS ||--o{ RECOMMENDATION_FAIRNESS_ASSESSMENTS : evaluates
    RECOMMENDATION_GOVERNANCE_AUDITS }o--|| RECOMMENDATION_GOVERNANCE_FINDINGS : audits

    RECOMMENDATION_EVALUATION_RUNS {
        bigserial id PK
        varchar evaluation_id UK
        varchar scope
        bigint tenant_id
        varchar metric_definitions_version
        varchar recommendation_rule_version
        timestamp window_start
        timestamp window_end
        bigint eligible_records_count
        bigint evaluated_records_count
        double_precision feedback_coverage_rate
        double_precision positive_feedback_rate
        double_precision dismissal_rate
        double_precision action_rate
        double_precision stale_recommendation_rate
        double_precision explanation_completeness_rate
        varchar status
        timestamp created_at
    }

    RECOMMENDATION_GOVERNANCE_FINDINGS {
        bigserial id PK
        varchar finding_id UK
        varchar evaluation_run_id FK
        bigint company_id
        varchar finding_type
        varchar severity
        varchar review_status
        varchar title
        varchar description
        varchar review_notes
        timestamp reviewed_at
        timestamp resolved_at
    }

    RECOMMENDATION_FAIRNESS_ASSESSMENTS {
        bigserial id PK
        varchar assessment_id UK
        varchar evaluation_run_id FK
        varchar operational_group_dimension
        varchar operational_group_value
        double_precision action_rate
        double_precision disparity_index
    }

    RECOMMENDATION_GOVERNANCE_AUDITS {
        bigserial id PK
        varchar action
        varchar entity_type
        varchar entity_id
        varchar performed_by
        timestamp timestamp
    }
```

---

## 2. Index Optimization

1. `idx_rec_eval_run_id`: Fast unique lookup by `evaluation_id`.
2. `idx_rec_eval_scope_tenant`: Multi-tenant filtering by `scope` and `tenant_id`.
3. `idx_rec_finding_status_sev`: Optimized for administrative finding queues filtering by `review_status` and `severity`.
4. `idx_rec_fairness_dimension`: Fast dimension-based disparity reporting.
5. `idx_rec_gov_audit_tenant`: Tenant-scoped audit trail retrieval.

---

## 3. Redis Cache Integration & Invalidation Strategy

PostgreSQL is the single source of truth for governance records. Redis is utilized strictly as an auxiliary caching layer for expensive aggregate metrics:
- **Cache Key Pattern**: `rec:gov:metrics:{scope}:{tenantId}:{window}`
- **TTL**: 15 minutes (900 seconds).
- **Invalidation Triggers**:
  - Automatically invalidated on new feedback submissions.
  - Invalidated upon evaluation run completion (`executeEvaluationRun`).
- **Resilience**: Redis cache misses or connection failures fall back seamlessly to synchronous database aggregation with zero user-facing errors.

