# Module 42: Recruitment Load & Scalability Test Plan

## 1. Objectives & Approach
The load testing strategy evaluates HirrApp under realistic operational patterns, establishing repeatable benchmarks across normal, peak, burst, and sustained traffic distributions.

---

## 2. Test Workload Profiles

### 2.1 Profile A: Smoke Performance Test
* **Objective:** Verify critical recruitment operations complete within latency limits under light load.
* **Concurrency:** 2 virtual workers.
* **Operations:** 30 operations (application submission, listing, interview schedule, offer query).
* **Warm-up:** 5 operations.
* **Stop Condition:** > 5% error rate or any unhandled exception.

### 2.2 Profile B: Normal Baseline Load Test
* **Objective:** Measure standard expected day-to-day recruiter and candidate activity.
* **Concurrency:** 4 concurrent workers.
* **Operations:** 100 operations.
* **Distribution:**
  - 40% Candidate Application Listing & Detail Queries
  - 25% Recruitment Pipeline Dashboard Inquiries
  - 15% Application Status Transitions & Submissions
  - 10% Interview Scheduling & Feedback Submissions
  - 10% Funnel Analytics & Reporting Queries
* **SLO Target:** p95 < 200 ms, error rate = 0.0%.

### 2.3 Profile C: Peak Concurrency Load Test
* **Objective:** Evaluate behavior during seasonal recruitment spikes (e.g., campus hiring or bulk job opening publication).
* **Concurrency:** 8 concurrent workers.
* **Operations:** 200 operations.
* **SLO Target:** p95 < 250 ms, throughput > 40 req/s.

### 2.4 Profile D: Burst Traffic Spike Test
* **Objective:** Simulate a sudden burst of 8–10 simultaneous candidate submissions or dashboard loads arriving within 10ms.
* **Mechanism:** Thread synchronization barrier (`CountDownLatch`).
* **Evaluation:** Measure peak latency, queue absorption, and post-burst recovery.

### 2.5 Profile E: Progressive Stress & Saturation Test
* **Objective:** Step up concurrency progressively (2 &rarr; 4 &rarr; 8 threads) to observe backpressure, connection acquisition time, and error bounding.
* **Stop Condition:** HikariCP connection pool timeout (> 30s) or thread deadlocks.

### 2.6 Profile F: Post-Load Drainage & Recovery Test
* **Objective:** Confirm that following peak and burst workloads, all database connections return to idle, memory is reclaimed, and background queues drain completely.

