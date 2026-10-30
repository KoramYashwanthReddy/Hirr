# Troubleshooting and Data Drift Reconciliation

## 1. Potential Drift Vectors

In asynchronous event-driven architectures, data drift can occur if:
- A consumer process crashes midway through transaction commits.
- Events are replayed or processed out of sequence.
- Historical data is migrated or patched via manual administrative scripts.

## 2. Drift Reconciliation Protocol

Module 35 incorporates an authoritative reconciliation engine:
- Method: `RecruitmentAdvancedAnalyticsService.reconcileDailyMetrics(Long companyId, LocalDate date)`
- Endpoint: `POST /api/v1/recruitment/analytics/reconcile?companyId=...&date=...`
- Protocol:
  1. Executes exact count aggregations on canonical source tables (`job_applications`, `interviews`, `job_offers`).
  2. Atomically overwrites the daily snapshot row in `recruitment_analytics_daily_metrics`.
  3. Restores 100% mathematical parity without service downtime.

## 3. Diagnostic Health Checks

1. Verify consumer health: Check `consumer_inbox` for consumer name `hyrrapp-recruitment.analytics-projection`.
2. Compare live counts: Run reconciliation script against sample dates and verify zero delta.

