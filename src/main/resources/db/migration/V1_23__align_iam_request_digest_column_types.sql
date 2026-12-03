-- Hibernate maps String digest values to VARCHAR; PostgreSQL CHAR produces bpchar
-- metadata and fails schema validation. The conversion preserves all digest values.
ALTER TABLE iam_access_requests
    ALTER COLUMN request_digest TYPE VARCHAR(64)
    USING request_digest::VARCHAR(64);

ALTER TABLE iam_access_approval_tasks
    ALTER COLUMN request_digest TYPE VARCHAR(64)
    USING request_digest::VARCHAR(64);
