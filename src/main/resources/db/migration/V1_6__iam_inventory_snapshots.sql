CREATE TABLE IF NOT EXISTS iam_inventory_snapshots (
    id BIGSERIAL PRIMARY KEY,
    snapshot_id VARCHAR(64) NOT NULL,
    baseline_id VARCHAR(160),
    application_id VARCHAR(160) NOT NULL,
    owning_service VARCHAR(160),
    repository_commit VARCHAR(160),
    build_id VARCHAR(160),
    discovery_status VARCHAR(32) NOT NULL,
    publication_status VARCHAR(32) NOT NULL,
    totals_json TEXT NOT NULL,
    manifest_json TEXT NOT NULL,
    warnings_json TEXT NOT NULL,
    integrity_sha256 VARCHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    completed_at TIMESTAMPTZ,
    created_by VARCHAR(160) NOT NULL,
    CONSTRAINT uk_iam_inventory_snapshot_id UNIQUE (snapshot_id),
    CONSTRAINT chk_iam_inventory_snapshot_publication CHECK (publication_status IN ('PUBLISHED', 'PARTIAL', 'FAILED')),
    CONSTRAINT chk_iam_inventory_snapshot_discovery CHECK (discovery_status IN ('COMPLETE', 'PARTIAL', 'FAILED'))
);

CREATE INDEX IF NOT EXISTS idx_iam_inventory_snapshot_created
    ON iam_inventory_snapshots (created_at DESC, id DESC);

CREATE INDEX IF NOT EXISTS idx_iam_inventory_snapshot_publication
    ON iam_inventory_snapshots (publication_status, created_at DESC);
