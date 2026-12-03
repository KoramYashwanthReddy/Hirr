-- Phase 1 application-usage inventory. Run on the production primary.
-- This reads PostgreSQL catalogs/statistics; it does not scan table contents or mutate data.
-- pg_stat_user_tables counters are cumulative only since stats_reset and do not prove
-- that a table has never been used. Capture stats_reset and the collection time.

SELECT
    current_database() AS database_name,
    current_setting('server_version') AS postgres_version,
    clock_timestamp() AS collected_at,
    db.stats_reset AS database_stats_reset_at,
    s.schemaname AS schema_name,
    s.relname AS table_name,
    pg_get_userbyid(c.relowner) AS owner_name,
    c.relkind AS relation_kind,
    s.n_live_tup AS estimated_live_rows,
    s.n_dead_tup AS estimated_dead_rows,
    s.seq_scan AS sequential_scans_since_stats_reset,
    s.seq_tup_read AS sequential_rows_read_since_stats_reset,
    s.idx_scan AS index_scans_since_stats_reset,
    s.idx_tup_fetch AS index_rows_fetched_since_stats_reset,
    s.n_tup_ins AS inserted_rows_since_stats_reset,
    s.n_tup_upd AS updated_rows_since_stats_reset,
    s.n_tup_del AS deleted_rows_since_stats_reset,
    s.last_vacuum,
    s.last_autovacuum,
    s.last_analyze,
    s.last_autoanalyze,
    pg_total_relation_size(c.oid) AS total_bytes,
    pg_size_pretty(pg_total_relation_size(c.oid)) AS total_size
FROM pg_stat_user_tables s
JOIN pg_class c ON c.oid = s.relid
JOIN pg_namespace n ON n.oid = c.relnamespace
JOIN pg_stat_database db ON db.datname = current_database()
WHERE n.nspname NOT IN ('pg_catalog', 'information_schema')
  AND n.nspname NOT LIKE 'pg_temp_%'
  AND n.nspname NOT LIKE 'pg_toast%'
ORDER BY s.schemaname, s.relname;
