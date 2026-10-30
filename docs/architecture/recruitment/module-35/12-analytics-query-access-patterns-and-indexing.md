# Analytics Query Access Patterns and Indexing

## 1. Index Strategy

To support high-throughput read patterns without table locks, Module 35 deploys dedicated B-Tree composite indexes:

1. **`idx_recruitment_daily_company_date`**:
   `ON recruitment_analytics_daily_metrics (company_id, metric_date)`
   Serves all multi-day company trend queries using an index-range scan.
2. **`idx_recruitment_daily_date`**:
   `ON recruitment_analytics_daily_metrics (metric_date)`
   Enables superadmin platform-wide rollups across all tenants for a single date.
3. **`uq_recruitment_daily_company_date`**:
   `UNIQUE (company_id, metric_date)`
   Guarantees strict single-row-per-day uniqueness per tenant.

## 2. PostgreSQL Query Optimization

- **Selective Range Scans**: `WHERE company_id = ? AND metric_date BETWEEN ? AND ?` executes an index range scan hitting only matching leaf pages.
- **Aggregation Pushdown**: Aggregations (`SUM(applications_received)`) compute directly over index-filtered tuples, avoiding full-table scans.
- **Vacuum and Fillfactor**: Configured with PostgreSQL defaults, requiring negligible maintenance due to append-mostly daily writes.

