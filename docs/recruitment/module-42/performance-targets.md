# Module 42: Performance Targets & Service Level Objectives (SLOs)

## 1. Overview
This document specifies the Service Level Objectives (SLOs), latency percentiles, throughput targets, and resource boundaries for HirrApp's recruitment subsystem.

---

## 2. Documented & Provisional Performance Targets

| Target ID | Operation / Metric | Measurement Type | Target Value | Approval / Source | Workload Assumptions |
|---|---|---|---|---|---|
| **SLO-01** | Candidate Application Listing | p95 Latency | **< 150 ms** | Approved (Module 36) | Normal Load; Page size = 10; Candidate authenticated |
| **SLO-02** | Candidate Application Listing | Throughput | **> 100 req/s** | Provisional (Target) | 8 concurrent virtual users |
| **SLO-03** | Application Submission | p95 Latency | **< 250 ms** | Approved (Module 13/41) | Includes dynamic form validation, status history, ledger, and outbox event write |
| **SLO-04** | Pipeline Dashboard Retrieval | p95 Latency | **< 200 ms** | Approved (Module 36/42) | Batch-optimized; 10–50 candidate cards per company board |
| **SLO-05** | Interview Schedule Query | p95 Latency | **< 100 ms** | Approved (Module 20) | Scoped to `company_id`; date range bounded; page size = 20 |
| **SLO-06** | Interview Booking Latency | p95 Latency | **< 200 ms** | Approved (Module 21) | Overlapping interval query + conflict detection |
| **SLO-07** | Evaluation Submission | p95 Latency | **< 150 ms** | Approved (Module 22) | Single scorecard write + candidate evaluation record |
| **SLO-08** | Job Offer Listing & Query | p95 Latency | **< 100 ms** | Approved (Module 23) | Tenant-filtered; paginated |
| **SLO-09** | Notification Retrieval | p95 Latency | **< 80 ms** | Approved (Module 34) | Paginated; unread first |
| **SLO-10** | Funnel Analytics Retrieval | p95 Latency | **< 150 ms** | Approved (Module 35/42) | Direct indexed database query without heap streaming |
| **SLO-11** | Outbox Batch Polling | Throughput | **> 200 events/s** | Approved (Module 30/40) | Batch size = 20; `FOR UPDATE SKIP LOCKED` |
| **SLO-12** | Redis Cache Hit Latency | Median Latency | **< 5 ms** | Approved (Module 36) | In-Memory / Lettuce client |
| **SLO-13** | Database Connection Pool | Max Acquisition | **< 30,000 ms** | HikariCP Invariant | Maximum pool size = 20; zero connection leak |
| **SLO-14** | Sustained Workload Stability | Error Rate | **< 0.1%** | Enterprise Requirement | Sustained 100+ operations; stable heap memory |
| **SLO-15** | Post-Load Recovery | Recovery Time | **< 3,000 ms** | Enterprise Requirement | System metrics return to baseline within 3s of traffic cessation |

---

## 3. Evaluation Criteria & Pass/Fail Rules
1. **Percentile Monotonicity Invariant:** `p50 <= p90 <= p95 <= p99 <= max` must strictly hold across all measurements.
2. **Error Rate Gate:** Sustained normal load error rate must be 0.0%.
3. **Database Safety Gate:** Zero connection starvation under load; zero connection leaks.

