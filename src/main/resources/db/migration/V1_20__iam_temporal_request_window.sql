-- Additive temporal request data. Existing requests retain their original semantics.
ALTER TABLE iam_access_requests ADD COLUMN valid_from TIMESTAMPTZ;
ALTER TABLE iam_access_requests ADD COLUMN valid_until TIMESTAMPTZ;
ALTER TABLE iam_access_requests ADD CONSTRAINT chk_iam_access_request_temporal_window
    CHECK ((valid_from IS NULL AND valid_until IS NULL)
        OR (valid_from IS NOT NULL AND valid_until IS NOT NULL AND valid_until > valid_from));
