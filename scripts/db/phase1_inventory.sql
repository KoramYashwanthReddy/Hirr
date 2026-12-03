-- Phase 1 exact inventory. This script is pgAdmin Query Tool compatible.
-- Run against a restored production snapshot, not the primary:
-- exact COUNT(*) scans every included table and may be expensive.
-- It creates only a session-local temporary table and returns metadata, not row data.
-- Collect application-usage statistics separately with phase1_live_stats.sql on primary.

CREATE TEMP TABLE IF NOT EXISTS phase1_table_reduction_exact_counts (
    schema_name text NOT NULL,
    table_name text NOT NULL,
    exact_rows bigint NOT NULL,
    PRIMARY KEY (schema_name, table_name)
) ON COMMIT PRESERVE ROWS;

TRUNCATE TABLE pg_temp.phase1_table_reduction_exact_counts;

DO $$
DECLARE
    table_record record;
    row_count bigint;
BEGIN
    FOR table_record IN
        SELECT n.nspname AS schema_name, c.relname AS table_name
        FROM pg_class c
        JOIN pg_namespace n ON n.oid = c.relnamespace
        WHERE c.relkind IN ('r', 'p')
          AND n.nspname NOT IN ('pg_catalog', 'information_schema')
          AND n.nspname NOT LIKE 'pg_temp_%'
          AND n.nspname NOT LIKE 'pg_toast%'
        ORDER BY n.nspname, c.relname
    LOOP
        EXECUTE format(
            'SELECT count(*)::bigint FROM %I.%I',
            table_record.schema_name,
            table_record.table_name
        ) INTO row_count;

        INSERT INTO pg_temp.phase1_table_reduction_exact_counts
            (schema_name, table_name, exact_rows)
        VALUES (table_record.schema_name, table_record.table_name, row_count);
    END LOOP;
END
$$;

-- Main inventory. A partitioned parent count includes its partitions; do not sum
-- parent and child counts together when calculating totals.
SELECT
    n.nspname AS schema_name,
    c.relname AS table_name,
    pg_get_userbyid(c.relowner) AS owner_name,
    c.relkind AS relation_kind,
    exact.exact_rows,
    CASE WHEN c.reltuples < 0 THEN NULL ELSE c.reltuples::bigint END AS estimated_rows,
    pg_total_relation_size(c.oid) AS total_bytes,
    pg_size_pretty(pg_total_relation_size(c.oid)) AS total_size,
    COALESCE(f.foreign_key_count, 0) AS foreign_key_count,
    COALESCE(i.index_count, 0) AS index_count
FROM pg_class c
JOIN pg_namespace n ON n.oid = c.relnamespace
JOIN pg_temp.phase1_table_reduction_exact_counts exact
  ON exact.schema_name = n.nspname AND exact.table_name = c.relname
LEFT JOIN LATERAL (
    SELECT count(*)::bigint AS foreign_key_count
    FROM pg_constraint con
    WHERE con.contype = 'f' AND con.conrelid = c.oid
) f ON true
LEFT JOIN LATERAL (
    SELECT count(*)::bigint AS index_count
    FROM pg_index ix
    WHERE ix.indrelid = c.oid
) i ON true
WHERE c.relkind IN ('r', 'p')
ORDER BY n.nspname, c.relname;

-- Foreign-key edges: the referenced side is included for dependency review.
SELECT
    src_ns.nspname AS source_schema,
    src.relname AS source_table,
    con.conname AS constraint_name,
    dst_ns.nspname AS referenced_schema,
    dst.relname AS referenced_table,
    pg_get_constraintdef(con.oid, true) AS definition
FROM pg_constraint con
JOIN pg_class src ON src.oid = con.conrelid
JOIN pg_namespace src_ns ON src_ns.oid = src.relnamespace
JOIN pg_class dst ON dst.oid = con.confrelid
JOIN pg_namespace dst_ns ON dst_ns.oid = dst.relnamespace
WHERE con.contype = 'f'
  AND src_ns.nspname NOT IN ('pg_catalog', 'information_schema')
  AND src_ns.nspname NOT LIKE 'pg_temp_%'
  AND src_ns.nspname NOT LIKE 'pg_toast%'
ORDER BY source_schema, source_table, constraint_name;
