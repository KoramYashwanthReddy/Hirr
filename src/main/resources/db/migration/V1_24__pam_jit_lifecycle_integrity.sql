-- Module 44: persist optimistic-lock and lifecycle integrity for privileged-access
-- requests. This remains workflow evidence only; it grants no authorization.
CREATE TABLE IF NOT EXISTS iam_privileged_access_requests (
    request_id VARCHAR(64) NOT NULL,
    requester_id BIGINT NOT NULL,
    requester_email VARCHAR(128) NOT NULL,
    target_user_id BIGINT NOT NULL,
    target_user_email VARCHAR(128) NOT NULL,
    requested_role VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    approver_id BIGINT,
    approver_email VARCHAR(128),
    approval_decision VARCHAR(32),
    purpose TEXT NOT NULL,
    created_at TIMESTAMPTZ,
    expires_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_iam_privileged_access_requests PRIMARY KEY (request_id)
);

ALTER TABLE iam_privileged_access_requests
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

ALTER TABLE iam_privileged_access_requests
    DROP CONSTRAINT IF EXISTS chk_iam_privileged_request_status;
ALTER TABLE iam_privileged_access_requests
    ADD CONSTRAINT chk_iam_privileged_request_status
        CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'EXPIRED', 'REVOKED', 'ACTIVATION_BLOCKED'));

CREATE INDEX IF NOT EXISTS idx_iam_privileged_requests_lifecycle
    ON iam_privileged_access_requests (status, expires_at);
