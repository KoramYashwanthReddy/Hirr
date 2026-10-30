# HirrApp Module 44: Database Migration & Schema Compatibility Standard

## 1. Schema Evolution Philosophy: Expand-Contract Pattern

In continuous deployment and cloud environments, application deployments and database migrations cannot occur simultaneously in a single zero-time instant. During a rolling or blue-green deployment, both version $N$ (old code) and version $N+1$ (new code) connect to the same PostgreSQL database concurrently.

To achieve zero downtime and safe rollback, HirrApp mandates the **Expand-Contract (Parallel Run) Migration Pattern**:

```mermaid
flowchart LR
    Phase1["Phase 1: Expand\n(Add nullable column / new table)\nBoth v1 and v2 run safely"] --> Phase2["Phase 2: Deploy Code\n(Deploy v2 code writing to new schema)\nRollback to v1 is 100% safe"]
    Phase2 --> Phase3["Phase 3: Backfill\n(Asynchronously migrate historical data)"]
    Phase3 --> Phase4["Phase 4: Contract\n(Deprecate & remove obsolete columns in next release)"]
```

---

## 2. Inventory of Recruitment Migrations (`src/main/resources/db/manual`)

The recruitment subsystem schema has evolved monotonically from `V91` to `V109`:
- `V91_1__recruitment_domain_foundation_and_integrity.sql`: Foundation tables, applicant tracking, enum constraints.
- `V92_1__recruitment_application_submission_and_cooldown.sql`: Duplicate prevention index, cooldown constraints.
- `V93_1__recruitment_document_and_evidence_management.sql`: Attachment tables, document metadata.
- `V94_1__interview_planning_and_interviewer_assignment.sql`: Interview plans, reviewer assignments.
- `V95_1__interview_scheduling_availability_and_conflict_detection.sql`: Slot availability, conflict detection bounds.
- `V96_1__calendar_integration_and_webhook_reliability.sql`: External calendar event synchronization.
- `V97_1__interview_evaluation_scorecards_and_feedback.sql`: Feedback scorecards, rating rubrics.
- `V98_1__hiring_decisions_and_approval_workflow.sql`: Hiring decision approvals and threshold tracking.
- `V99_1__job_offers_compensation_and_approvals.sql`: Offer letters, compensation tiers, approval chain.
- `V100_1__offer_delivery_negotiation_and_acceptance.sql`: Candidate counter-offers and signatures.
- `V101_1__pre_hire_verification_and_hiring_confirmation.sql`: Background check verifications.
- `V102_1__recruitment_communication_management.sql`: Email communication logs, message history.
- `V103_1__recruitment_workflow_and_task_automation.sql`: Task automation and state machines.
- `V104_1__recruitment_consumer_inbox_and_idempotency.sql`: Idempotency keys, consumer inboxes.
- `V105_1__recruitment_distributed_consistency_and_recovery.sql`: Outbox event recovery, lease locks.
- `V106_1__recruitment_audit_privacy_retention_and_governance.sql`: GDPR privacy redaction, retention tags.
- `V107_1__recruitment_notifications_background_jobs_and_retries.sql`: Retry queues, dead-letter storage.
- `V108_1__recruitment_analytics_reporting_and_read_models.sql`: Materialized read models, analytics tables.
- `V109_1__recruitment_caching_and_performance_optimization.sql`: Performance indexes (`(company_id, job_id, created_at)`).

---

## 3. Backward Compatibility & Rollback Safety Rules

1. **Forward-Only Migration Invariant:**
   - Database migrations are **strictly forward-only**. Reverting application code from version $N+1$ to $N$ must **NEVER** trigger automatic down-migrations (`DROP TABLE` or `ALTER TABLE DROP COLUMN`).
   - If an emergency rollback of application code occurs, the database schema remains at version $N+1$. Because all $N+1$ migrations are purely additive (expand phase), version $N$ code continues operating without errors.
2. **Prohibition of Destructive Operations:**
   - No `DROP TABLE`, `TRUNCATE`, `ALTER TABLE DROP COLUMN`, or destructive renaming of columns is permitted in routine feature releases.
   - Column removals require a 2-release deprecation window:
     * Release 1: Application stops reading/writing column.
     * Release 2: Column dropped in separate dedicated maintenance script.
3. **Database Port Preservation:**
   - Host PostgreSQL port **5432** is preserved without modification across all local, Docker, and staging environments.

