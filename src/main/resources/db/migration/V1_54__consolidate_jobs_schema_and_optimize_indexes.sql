-- Expand the Jobs aggregates before retiring any legacy writer or table.
-- This migration deliberately retains the source tables for rollback and
-- for the existing application and service paths that still use them.

ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS workspace_id BIGINT;
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS workplace_type VARCHAR(50);
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS is_public BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS archived_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS form_schema JSONB NOT NULL DEFAULT '{}'::jsonb;
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS screening_config JSONB NOT NULL DEFAULT '{}'::jsonb;
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS distribution_config JSONB NOT NULL DEFAULT '{}'::jsonb;
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS metadata JSONB NOT NULL DEFAULT '{}'::jsonb;

-- These columns predate V1_54 on clean installs. The guards also support an
-- existing database that was baselined at V1 with a partial historical DDL.
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS salary_min NUMERIC(15, 2);
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS salary_max NUMERIC(15, 2);
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS required_skills VARCHAR(2000);
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS applications_count INT DEFAULT 0;
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS assigned_recruiter_id BIGINT;
UPDATE job_postings SET applications_count = 0 WHERE applications_count IS NULL;
ALTER TABLE job_postings ALTER COLUMN applications_count SET DEFAULT 0;
ALTER TABLE job_postings ALTER COLUMN applications_count SET NOT NULL;

-- Both ACTIVE and PUBLISHED occur in existing public-job reads. Preserve the
-- old visibility semantics when populating the new public flag.
UPDATE job_postings
SET is_public = FALSE
WHERE status IS NULL OR UPPER(status) NOT IN ('ACTIVE', 'PUBLISHED');

-- PostgreSQL 16 pg_input_is_valid prevents malformed historical text from
-- aborting the migration. Preserve unparseable input for repair rather than
-- silently discarding it. Date-only values use UTC midnight.
UPDATE job_postings
SET metadata = jsonb_set(metadata, '{legacyApplicationDeadline}', to_jsonb(application_deadline), TRUE)
WHERE application_deadline IS NOT NULL
  AND BTRIM(application_deadline) <> ''
  AND NOT pg_input_is_valid(application_deadline, 'timestamp with time zone');
ALTER TABLE job_postings
    ALTER COLUMN application_deadline TYPE TIMESTAMP WITH TIME ZONE
    USING CASE
        WHEN application_deadline IS NULL OR BTRIM(application_deadline) = '' THEN NULL
        WHEN application_deadline ~ '^\d{4}-\d{2}-\d{2}$'
             AND pg_input_is_valid(application_deadline, 'date')
            THEN application_deadline::date::timestamp AT TIME ZONE 'UTC'
        WHEN application_deadline ~ '^\d{4}-\d{2}-\d{2}'
             AND pg_input_is_valid(application_deadline, 'timestamp with time zone')
            THEN application_deadline::timestamp with time zone
        ELSE NULL
    END;

ALTER TABLE job_requisitions ADD COLUMN IF NOT EXISTS approval_chain JSONB NOT NULL DEFAULT '{}'::jsonb;
ALTER TABLE job_requisitions ADD COLUMN IF NOT EXISTS workflow_template JSONB NOT NULL DEFAULT '{}'::jsonb;
-- Reusable templates have no job/requisition parent. Keep their full history
-- on the owning company so a later contract migration can retire the tables.
ALTER TABLE companies ADD COLUMN IF NOT EXISTS job_form_templates JSONB NOT NULL DEFAULT '{}'::jsonb;
ALTER TABLE companies ADD COLUMN IF NOT EXISTS job_requisition_workflow_templates JSONB NOT NULL DEFAULT '{}'::jsonb;
ALTER TABLE companies ADD COLUMN IF NOT EXISTS hiring_templates JSONB NOT NULL DEFAULT '{}'::jsonb;

-- Persist immutable form-version identifiers as well as their schemas. A
-- submitted application can continue to resolve its original form_version_id.
UPDATE job_postings j
SET form_schema = jsonb_build_object(
    'forms', COALESCE((
        SELECT jsonb_agg(
            jsonb_build_object(
                'id', f.id,
                'name', f.name,
                'description', f.description,
                'isTemplate', f.is_template,
                'currentDraftVersion', f.current_draft_version,
                'publishedVersion', f.published_version,
                'versions', COALESCE((
                    SELECT jsonb_agg(jsonb_build_object(
                        'id', fv.id,
                        'versionNumber', fv.version_number,
                        'status', fv.status,
                        'schema', CASE
                            WHEN fv.schema_json IS NULL THEN 'null'::jsonb
                            WHEN pg_input_is_valid(fv.schema_json, 'jsonb') THEN fv.schema_json::jsonb
                            ELSE to_jsonb(fv.schema_json)
                        END,
                        'publishedAt', fv.published_at,
                        'publishedBy', fv.published_by
                    ) ORDER BY fv.version_number, fv.id)
                    FROM job_form_versions fv WHERE fv.form_id = f.id
                ), '[]'::jsonb)
            ) ORDER BY f.id
        )
        FROM job_forms f WHERE f.job_id = j.id
          AND (f.company_id IS NULL OR f.company_id = j.company_id)
    ), '[]'::jsonb)
)
WHERE EXISTS (SELECT 1 FROM job_forms f WHERE f.job_id = j.id
              AND (f.company_id IS NULL OR f.company_id = j.company_id));

UPDATE companies c
SET job_form_templates = jsonb_build_object('templates', COALESCE((
    SELECT jsonb_agg(jsonb_build_object(
        'id', f.id,
        'name', f.name,
        'description', f.description,
        'templateCategory', f.template_category,
        'currentDraftVersion', f.current_draft_version,
        'publishedVersion', f.published_version,
        'versions', COALESCE((
            SELECT jsonb_agg(jsonb_build_object(
                'id', fv.id,
                'versionNumber', fv.version_number,
                'status', fv.status,
                'schema', CASE
                    WHEN fv.schema_json IS NULL THEN 'null'::jsonb
                    WHEN pg_input_is_valid(fv.schema_json, 'jsonb') THEN fv.schema_json::jsonb
                    ELSE to_jsonb(fv.schema_json)
                END,
                'publishedAt', fv.published_at,
                'publishedBy', fv.published_by
            ) ORDER BY fv.version_number, fv.id)
            FROM job_form_versions fv WHERE fv.form_id = f.id
        ), '[]'::jsonb)
    ) ORDER BY f.id)
    FROM job_forms f WHERE f.company_id = c.id AND f.job_id IS NULL
), '[]'::jsonb))
WHERE EXISTS (SELECT 1 FROM job_forms f WHERE f.company_id = c.id AND f.job_id IS NULL);

-- Applications retain the exact published form shape independently of the
-- source version row. A logical form_version_id remains for API compatibility.
ALTER TABLE job_applications
    ADD COLUMN IF NOT EXISTS form_snapshot JSONB NOT NULL DEFAULT '{}'::jsonb;
UPDATE job_applications a
SET form_snapshot = COALESCE((
    SELECT (to_jsonb(fv) - 'schema_json') || jsonb_build_object(
        'fields', CASE
            WHEN fv.schema_json IS NULL THEN 'null'::jsonb
            WHEN pg_input_is_valid(fv.schema_json, 'jsonb') THEN fv.schema_json::jsonb
            ELSE to_jsonb(fv.schema_json)
        END
    )
    FROM job_form_versions fv WHERE fv.id = a.form_version_id
), jsonb_build_object('formVersionId', a.form_version_id))
WHERE a.form_version_id IS NOT NULL;

UPDATE job_postings j
SET screening_config = jsonb_build_object(
    'criteria', COALESCE((
        SELECT jsonb_agg(jsonb_build_object(
            'id', c.id,
            'version', c.version,
            'title', c.title,
            'description', c.description,
            'minimumPassingScore', c.minimum_passing_score,
            'isWeighted', c.is_weighted,
            'isActive', c.is_active,
            'items', COALESCE((
                SELECT jsonb_agg(to_jsonb(i) ORDER BY i.display_order, i.id)
                FROM job_screening_criterion_items i WHERE i.criteria_id = c.id
            ), '[]'::jsonb)
        ) ORDER BY c.version, c.id)
        FROM job_screening_criteria c WHERE c.job_id = j.id AND c.company_id = j.company_id
    ), '[]'::jsonb)
)
WHERE EXISTS (SELECT 1 FROM job_screening_criteria c WHERE c.job_id = j.id AND c.company_id = j.company_id);

-- Preserve the exact criterion definition used for historical application
-- assessments before a later contract migration removes the cross-slice FK.
ALTER TABLE application_screening_item_assessments
    ADD COLUMN IF NOT EXISTS criterion_snapshot JSONB NOT NULL DEFAULT '{}'::jsonb;
UPDATE application_screening_item_assessments a
SET criterion_snapshot = COALESCE(
    (SELECT to_jsonb(i) FROM job_screening_criterion_items i WHERE i.id = a.criterion_item_id),
    jsonb_build_object('id', a.criterion_item_id, 'name', a.criterion_name,
                       'category', a.category, 'score', a.score, 'passed', a.passed)
);

UPDATE job_postings j
SET distribution_config = jsonb_build_object(
    'publications', COALESCE((
        SELECT jsonb_agg(to_jsonb(p) ORDER BY p.provider, p.id)
        FROM job_syndication_publications p
        WHERE p.job_id = j.id AND (p.company_id IS NULL OR p.company_id = j.company_id)
    ), '[]'::jsonb)
)
WHERE EXISTS (SELECT 1 FROM job_syndication_publications p WHERE p.job_id = j.id);

UPDATE job_postings j
SET metadata = jsonb_set(metadata, '{latestRiskAssessment}', (
    SELECT to_jsonb(r) FROM job_risk_assessments r
    WHERE r.job_id = j.id
    ORDER BY r.assessment_timestamp DESC, r.id DESC
    LIMIT 1
), TRUE)
WHERE EXISTS (SELECT 1 FROM job_risk_assessments r WHERE r.job_id = j.id);

UPDATE job_requisitions q
SET approval_chain = jsonb_build_object(
    'stages', COALESCE((
        SELECT jsonb_agg(to_jsonb(s) ORDER BY s.stage_order, s.id)
        FROM requisition_approval_stages s
        WHERE s.requisition_id = q.id AND s.company_id = q.company_id
    ), '[]'::jsonb)
)
WHERE EXISTS (SELECT 1 FROM requisition_approval_stages s WHERE s.requisition_id = q.id AND s.company_id = q.company_id);

UPDATE job_requisitions q
SET workflow_template = (to_jsonb(t) - 'stages_json') || jsonb_build_object(
    'stages', CASE
        WHEN pg_input_is_valid(t.stages_json, 'jsonb') THEN t.stages_json::jsonb
        ELSE to_jsonb(t.stages_json)
    END
)
FROM company_requisition_workflow_templates t
WHERE t.id = (
    SELECT t2.id FROM company_requisition_workflow_templates t2
    WHERE t2.company_id = q.company_id
      AND (t2.department = q.department OR t2.department IS NULL)
    ORDER BY (t2.department = q.department) DESC, t2.is_default DESC, t2.id DESC
    LIMIT 1
);

UPDATE companies c
SET job_requisition_workflow_templates = jsonb_build_object('templates', COALESCE((
    SELECT jsonb_agg((to_jsonb(t) - 'stages_json') || jsonb_build_object(
        'stages', CASE
            WHEN pg_input_is_valid(t.stages_json, 'jsonb') THEN t.stages_json::jsonb
            ELSE to_jsonb(t.stages_json)
        END
    ) ORDER BY t.id)
    FROM company_requisition_workflow_templates t WHERE t.company_id = c.id
), '[]'::jsonb))
WHERE EXISTS (SELECT 1 FROM company_requisition_workflow_templates t WHERE t.company_id = c.id);

UPDATE companies
SET hiring_templates = jsonb_build_object(
    'forms', COALESCE(job_form_templates -> 'templates', '[]'::jsonb),
    'requisitionWorkflows', COALESCE(job_requisition_workflow_templates -> 'templates', '[]'::jsonb)
);

-- The monolith responsiveness service actively uses this historical manual
-- table, which Flyway does not scan.
CREATE TABLE IF NOT EXISTS recruiter_response_commitments (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    job_id BIGINT,
    commitment_scope VARCHAR(20) NOT NULL,
    expected_duration_value INT NOT NULL,
    expected_duration_unit VARCHAR(20) NOT NULL,
    candidate_explanation TEXT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    effective_from TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    effective_to TIMESTAMP WITH TIME ZONE,
    created_by_user_id BIGINT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_rrc_duration_val CHECK (expected_duration_value > 0),
    CONSTRAINT chk_rrc_scope CHECK (commitment_scope IN ('COMPANY', 'JOB')),
    CONSTRAINT chk_rrc_unit CHECK (expected_duration_unit IN ('HOURS', 'BUSINESS_DAYS', 'CALENDAR_DAYS')),
    CONSTRAINT chk_rrc_status CHECK (status IN ('DRAFT', 'ACTIVE', 'EXPIRED', 'WITHDRAWN')),
    CONSTRAINT fk_rrc_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_rrc_job FOREIGN KEY (job_id) REFERENCES job_postings(id) ON DELETE CASCADE,
    CONSTRAINT fk_rrc_user FOREIGN KEY (created_by_user_id) REFERENCES users(id) ON DELETE SET NULL
);
CREATE INDEX IF NOT EXISTS idx_rrc_company_status ON recruiter_response_commitments (company_id, status);
CREATE INDEX IF NOT EXISTS idx_rrc_job_status ON recruiter_response_commitments (job_id, status);
CREATE INDEX IF NOT EXISTS idx_rrc_scope ON recruiter_response_commitments (commitment_scope);
CREATE INDEX IF NOT EXISTS idx_rrc_effective ON recruiter_response_commitments (effective_from, effective_to);

CREATE INDEX IF NOT EXISTS idx_job_postings_company_status_created_id
    ON job_postings (company_id, status, created_at DESC, id DESC);
CREATE INDEX IF NOT EXISTS idx_job_postings_public_active_feed
    ON job_postings (created_at DESC, id DESC, category_id, location_id)
    WHERE status = 'PUBLISHED' AND is_public = TRUE AND archived_at IS NULL;
CREATE INDEX IF NOT EXISTS idx_job_postings_public_legacy_active_feed
    ON job_postings (created_at DESC, id DESC)
    WHERE status = 'ACTIVE' AND is_public = TRUE AND archived_at IS NULL;
CREATE INDEX IF NOT EXISTS idx_job_requisitions_company_status_created_id
    ON job_requisitions (company_id, status, created_at DESC, id DESC);
CREATE INDEX IF NOT EXISTS idx_job_postings_screening_gin
    ON job_postings USING GIN (screening_config jsonb_path_ops);
CREATE INDEX IF NOT EXISTS idx_job_postings_distribution_gin
    ON job_postings USING GIN (distribution_config jsonb_path_ops);
-- idx_saved_jobs_user_created already covers (user_id, created_at DESC).
CREATE INDEX IF NOT EXISTS idx_job_alerts_user_created
    ON job_alerts (user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_job_promotions_company_job_status
    ON job_promotions (company_id, job_id, status);
CREATE INDEX IF NOT EXISTS idx_job_fraud_reports_job_status_created
    ON job_fraud_reports (job_id, status, created_at DESC);

-- Retain status-only indexes used by cross-company administrative searches.
-- The tenant index is covered by the new left-prefix composite index.
DROP INDEX IF EXISTS idx_job_postings_company_id;
DROP INDEX IF EXISTS idx_job_requisitions_company;
