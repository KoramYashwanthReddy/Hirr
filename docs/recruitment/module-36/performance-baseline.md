# Performance Baseline and Measurement Report

## 1. Environment & Configuration
- **Host**: Windows Dev Workstation
- **Database**: PostgreSQL 16 on port `5432`
- **Application Port**: 8080
- **Connection Pool**: HikariCP (max 20, min idle 5, conn timeout 30,000ms)
- **Redis Connection**: Standalone Lettuce Client (timeout 2,000ms, max active pool 16)

## 2. Baseline Measurements (Pre-Optimization)

| Component / Endpoint | Pre-Optimization P50 | Pre-Optimization P95 | DB Queries / Request |
|---|---|---|---|
| Recruiter Dashboard (`/api/recruiter/analytics`) | 125 ms | 280 ms | 4 queries |
| Funnel Range Scan (30-day window) | 165 ms | 340 ms | 3 queries |
| Interview Schedule List | 95 ms | 210 ms | 2 queries |
| Offer Pipeline Aggregation | 80 ms | 190 ms | 2 queries |
| Scorecard Turnaround Metrics | 110 ms | 250 ms | 2 queries |

## 3. Observed Latency Drivers
1. **Repeated DB Queries**: Multiple recruiters accessing the dashboard simultaneously fired identical grouping and date-range queries against `job_applications` and `interviews`.
2. **Sequential Scans**: Lack of composite `(company_id, created_at)` indexes caused PostgreSQL to perform Bitmap Heap Scans or Seq Scans over non-matching dates within tenant partitions.
3. **Frontend Rapid Toggling**: Selecting between "7d", "30d", and "90d" in the recruiter UI immediately triggered concurrent HTTP requests without debouncing.

