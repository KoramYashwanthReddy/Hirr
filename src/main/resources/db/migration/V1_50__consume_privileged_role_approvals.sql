-- A successfully executed role change consumes its one-use approval.
ALTER TABLE iam_privileged_access_requests
    DROP CONSTRAINT IF EXISTS chk_iam_privileged_request_status;

ALTER TABLE iam_privileged_access_requests
    ADD CONSTRAINT chk_iam_privileged_request_status
    CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'EXPIRED',
                     'REVOKED', 'ACTIVATION_BLOCKED', 'CONSUMED'));
