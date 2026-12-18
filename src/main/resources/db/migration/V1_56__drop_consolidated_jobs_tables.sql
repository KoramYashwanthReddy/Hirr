-- Contract the Jobs aggregates after V1_54 and the Java writer/read cutover.
-- Deploy only after all old application instances have stopped writing these
-- tables and historical audit data has been exported/preserved by operations.
-- The isolated Jobs service retains its own audit and search-outbox tables.
-- No retained table or column is removed by this migration.

-- V1_54 preserves the evaluated criterion in criterion_snapshot. The original
-- criterion_item_id remains a logical historical identifier. Older installations
-- also have the V68_1 FK from job_applications.form_version_id; V1_54 preserves
-- that version in form_snapshot. Remove only these two known cross-slice FKs.
-- Keep both identifier columns and snapshots. Discover the constraint names
-- because PostgreSQL-generated constraint names can differ on upgraded schemas.
DO $$
DECLARE
    legacy_fk RECORD;
BEGIN
    FOR legacy_fk IN
        SELECT c.conname, n.nspname, t.relname
        FROM pg_constraint c
        JOIN pg_class t ON t.oid = c.conrelid
        JOIN pg_namespace n ON n.oid = t.relnamespace
        WHERE c.contype = 'f'
          AND (
              (c.conrelid = to_regclass('application_screening_item_assessments')
               AND c.confrelid = to_regclass('job_screening_criterion_items'))
              OR
              (c.conrelid = to_regclass('job_applications')
               AND c.confrelid = to_regclass('job_form_versions'))
          )
    LOOP
        EXECUTE format('ALTER TABLE %I.%I DROP CONSTRAINT %I',
                       legacy_fk.nspname, legacy_fk.relname, legacy_fk.conname);
    END LOOP;
END
$$;

-- Child tables precede parents. Unexpected dependencies must fail explicitly;
-- do not implicitly remove unrelated constraints, views, tables or columns.
DROP TABLE IF EXISTS job_form_versions;
DROP TABLE IF EXISTS job_forms;
DROP TABLE IF EXISTS job_screening_criterion_items;
DROP TABLE IF EXISTS job_screening_criteria;
DROP TABLE IF EXISTS job_syndication_publications;
DROP TABLE IF EXISTS job_risk_assessments;
DROP TABLE IF EXISTS requisition_approval_stages;
DROP TABLE IF EXISTS company_requisition_workflow_templates;
DROP TABLE IF EXISTS job_requisition_audits;
DROP TABLE IF EXISTS job_alert_deliveries;
DROP TABLE IF EXISTS bulk_job_row_results;
DROP TABLE IF EXISTS bulk_job_batches;
