-- ============================================================================
-- V56_1__recommendation_quality_and_analytics_snapshots.sql
-- HirrApp Recommendation Engine — Module 24: Recommendation Quality Evaluation & Performance Analytics
-- ============================================================================

CREATE TABLE IF NOT EXISTS recommendation_metric_snapshots (
    id BIGSERIAL PRIMARY KEY,
    snapshot_date DATE NOT NULL,
    category VARCHAR(50) NOT NULL,
    company_id BIGINT,
    ranking_version VARCHAR(50),
    total_impressions BIGINT DEFAULT 0,
    unique_users_exposed BIGINT DEFAULT 0,
    attributed_clicks BIGINT DEFAULT 0,
    attributed_saves BIGINT DEFAULT 0,
    attributed_dismissals BIGINT DEFAULT 0,
    attributed_applications BIGINT DEFAULT 0,
    attributed_interviews BIGINT DEFAULT 0,
    ctr DOUBLE PRECISION DEFAULT 0.0,
    save_rate DOUBLE PRECISION DEFAULT 0.0,
    dismissal_rate DOUBLE PRECISION DEFAULT 0.0,
    application_rate DOUBLE PRECISION DEFAULT 0.0,
    precision_at_k DOUBLE PRECISION DEFAULT 0.0,
    mrr DOUBLE PRECISION DEFAULT 0.0,
    ndcg_at_k DOUBLE PRECISION DEFAULT 0.0,
    catalog_coverage DOUBLE PRECISION DEFAULT 0.0,
    intra_list_diversity DOUBLE PRECISION DEFAULT 0.0,
    freshness_rate_7d DOUBLE PRECISION DEFAULT 0.0,
    avg_latency_ms DOUBLE PRECISION DEFAULT 0.0,
    cache_hit_rate DOUBLE PRECISION DEFAULT 0.0,
    sample_status VARCHAR(30) NOT NULL DEFAULT 'SUFFICIENT',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_rec_snap_date_cat
    ON recommendation_metric_snapshots (snapshot_date, category);

CREATE INDEX IF NOT EXISTS idx_rec_snap_company_date
    ON recommendation_metric_snapshots (company_id, snapshot_date);

CREATE INDEX IF NOT EXISTS idx_rec_snap_ranking_version
    ON recommendation_metric_snapshots (ranking_version, snapshot_date);
