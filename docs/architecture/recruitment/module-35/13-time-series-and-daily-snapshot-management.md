# Time-Series and Daily Snapshot Management

## 1. Snapshot Lifecycle

Each day's metrics are maintained in `recruitment_analytics_daily_metrics`:

1. **Intra-Day Real-Time Mutation**: Events occurring throughout the current day continuously increment counters on the current day's row.
2. **End-of-Day Freezing**: When UTC midnight passes, previous dates become immutable snapshots of historical throughput.
3. **Reconciliation Job**: A daily background reconciliation job verifies counts against canonical tables (`job_applications`, `interviews`, `job_offers`) to guarantee zero data drift.

## 2. Retention and Pruning

In accordance with Module 33 Data Governance policies:
- Detailed daily metric snapshots are retained for 36 months for enterprise audit and reporting.
- An optional aggregation job can roll older daily metrics into monthly aggregates if storage exceeds retention limits.

