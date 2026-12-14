-- Synchronize job_applications and application_status_history status CHECK constraints with ApplicationStatus enum
ALTER TABLE application_status_history DROP CONSTRAINT IF EXISTS application_status_history_new_status_check;
ALTER TABLE application_status_history DROP CONSTRAINT IF EXISTS application_status_history_previous_status_check;
ALTER TABLE application_status_history DROP CONSTRAINT IF EXISTS chk_app_status_history_new_status;
ALTER TABLE application_status_history DROP CONSTRAINT IF EXISTS chk_app_status_history_prev_status;

ALTER TABLE application_status_history
    ADD CONSTRAINT chk_app_status_history_new_status
        CHECK (new_status IN ('APPLIED', 'SCREENING', 'SHORTLISTED', 'INTERVIEW', 'OFFER', 'HIRED', 'REJECTED', 'WITHDRAWN'));

ALTER TABLE application_status_history
    ADD CONSTRAINT chk_app_status_history_prev_status
        CHECK (previous_status IS NULL OR previous_status IN ('APPLIED', 'SCREENING', 'SHORTLISTED', 'INTERVIEW', 'OFFER', 'HIRED', 'REJECTED', 'WITHDRAWN'));

ALTER TABLE job_applications DROP CONSTRAINT IF EXISTS job_applications_status_check;
ALTER TABLE job_applications DROP CONSTRAINT IF EXISTS chk_job_applications_status;

ALTER TABLE job_applications
    ADD CONSTRAINT chk_job_applications_status
        CHECK (status IN ('APPLIED', 'SCREENING', 'SHORTLISTED', 'INTERVIEW', 'OFFER', 'HIRED', 'REJECTED', 'WITHDRAWN'));
