-- Module 44: protect the pre-existing privileged-request workflow against stale writes.
-- This migration deliberately does not create a new authorization source; canonical IAM
-- authority remains required before any approved request can be activated.

ALTER TABLE iam_privileged_access_requests
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

ALTER TABLE iam_privileged_access_requests
    DROP CONSTRAINT IF EXISTS chk_iam_privileged_request_status;
ALTER TABLE iam_privileged_access_requests
    ADD CONSTRAINT chk_iam_privileged_request_status
        CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'EXPIRED', 'REVOKED', 'ACTIVATION_BLOCKED'));

CREATE INDEX IF NOT EXISTS idx_iam_privileged_requests_lifecycle
    ON iam_privileged_access_requests (status, expires_at);
