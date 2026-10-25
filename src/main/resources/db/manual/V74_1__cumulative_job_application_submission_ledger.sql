-- WS1.5: durable cumulative job application submissions and idempotency keys.
-- Apply after V68_1 and before deploying the application version that writes this table.
BEGIN;

CREATE TABLE IF NOT EXISTS job_application_submission_ledger (
    id BIGSERIAL PRIMARY KEY,
    job_id BIGINT NOT NULL,
    application_id BIGINT,
    applicant_user_id BIGINT,
    idempotency_key_hash VARCHAR(64),
    request_hash VARCHAR(64),
    record_type VARCHAR(20) NOT NULL DEFAULT 'SUBMISSION',
    submission_count BIGINT NOT NULL DEFAULT 1,
    submitted_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_job_application_submission_ledger_count CHECK (submission_count >= 0),
    CONSTRAINT chk_job_application_submission_ledger_type CHECK (record_type IN ('BASELINE', 'SUBMISSION'))
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_job_app_submission_idempotency
    ON job_application_submission_ledger (job_id, applicant_user_id, idempotency_key_hash)
    WHERE idempotency_key_hash IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uk_job_app_submission_application
    ON job_application_submission_ledger (application_id)
    WHERE application_id IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uk_job_app_submission_baseline
    ON job_application_submission_ledger (job_id)
    WHERE record_type = 'BASELINE';
CREATE INDEX IF NOT EXISTS idx_job_app_submission_ledger_job
    ON job_application_submission_ledger (job_id, submitted_at);

-- Seed each currently known job once. Existing counters are treated as historical
-- lower bounds; linked application rows can raise a stale count. Existing higher
-- counters are preserved because deleted historical rows cannot be reconstructed.
DO $$
DECLARE
    baseline RECORD;
BEGIN
    FOR baseline IN
        SELECT j.id AS job_id,
               GREATEST(COALESCE(j.applications_count, 0)::BIGINT, COUNT(a.id)) AS count_value
        FROM job_postings j
        LEFT JOIN job_applications a ON a.job_id = j.id
        GROUP BY j.id, j.applications_count
    LOOP
        IF NOT EXISTS (
            SELECT 1 FROM job_application_submission_ledger l WHERE l.job_id = baseline.job_id
        ) THEN
            IF baseline.count_value > 2147483647 THEN
                RAISE EXCEPTION 'Job % has % historical submissions, exceeding applications_count INT capacity',
                    baseline.job_id, baseline.count_value;
            END IF;

            UPDATE job_postings
            SET applications_count = baseline.count_value::INTEGER
            WHERE id = baseline.job_id
              AND (applications_count IS NULL OR applications_count::BIGINT < baseline.count_value);

            INSERT INTO job_application_submission_ledger
                (job_id, record_type, submission_count, submitted_at)
            VALUES (baseline.job_id, 'BASELINE', baseline.count_value, CURRENT_TIMESTAMP);
        END IF;
    END LOOP;
END $$;

COMMIT;
