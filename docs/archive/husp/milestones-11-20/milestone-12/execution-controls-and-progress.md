# Module 12: Execution Controls and Progress

## 1. Overview
The backfill system provides flexible execution controls allowing operators to configure batch size, limit record volume, target specific domains, preview with dry runs, and receive real-time execution metrics.

## 2. Request Configuration Parameters (`BackfillBatchRequest`)
Operators control execution via `BackfillBatchRequest`:
* **`domain`**: Target single domain (`CANDIDATE`, `JOB`, `COMPANY`, `DOCUMENT`) or `null` for sequential backfill across all domains.
* **`batchSize`**: Keyset pagination fetch size. Default is 100, clamped safely between 1 and 1,000.
* **`maxRecords`**: Bounded record cap for pilot testing or throttled backfills. Default is `null` (unlimited).
* **`startFromId`**: Explicit starting cursor override (ignoring previous checkpoint if desired).
* **`dryRun`**: Simulation toggle (default `false`).
* **`runId`**: Correlation UUID for tracking and resumption.

## 3. Execution Reporting (`BackfillExecutionReport`)
Every backfill run outputs a comprehensive report detailing metrics across all domains:
* `runId`: Execution identifier.
* `status`: Overall lifecycle status (`COMPLETED`, `COMPLETED_WITH_ERRORS`, `FAILED`).
* `dryRun`: Whether run was simulated.
* `startedAt` / `completedAt` / `durationMs`: High-precision timing telemetry.
* `totalDiscovered`: Total records queried from PostgreSQL projections.
* `totalEligible`: Records passing business screening.
* `totalIndexed`: Records successfully committed to OpenSearch.
* `totalSkipped`: Ineligible records filtered out.
* `totalFailed`: Documents encountering errors.
* `domainReports`: Per-domain breakdowns with specific error messages for diagnostics.

## 4. Bounded Resource Utilization
* **Heap Safety**: Keyset pagination fetches in discrete batches ($B \le 1,000$), ensuring predictable heap utilization and avoiding `OutOfMemoryError`.
* **Database Connection Efficiency**: Short-lived, read-only SELECT queries with index seek execution do not hold long database transactions or locks.

