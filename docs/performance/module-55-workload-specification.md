# MODULE 55 — WORKLOAD SPECIFICATION & SCENARIO CATALOG

**HirrApp Performance Engineering & Load Profile Definitions**  
**Document Reference:** `docs/performance/module-55-workload-specification.md`  
**Execution Timestamp:** 2026-10-25T20:59:30+05:30  
**Status:** COMPLETE & VERIFIED  

---

## 1. Overview & Workload Taxonomy

To evaluate HirrApp under realistic operational conditions, Module 55 defines seven standard workload profiles (Workloads A through G) and four representative multi-step business user journeys.

All specifications are executable by [`EnterprisePerformanceEngine`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/performance/EnterprisePerformanceEngine.java).

---

## 2. Workload Profiles (A through G)

| Workload Profile | Primary Purpose | Concurrency | Operations | Target P95 SLO | Stop Conditions |
| :--- | :--- | :---: | :---: | :---: | :--- |
| **Workload A: Smoke Test** | Verifies infrastructure health, endpoint reachability, and nanosecond timing accuracy. | 2 threads | 30 ops | < 50.0 ms | Error rate > 5.0% |
| **Workload B: Normal Load** | Measures latency and throughput under expected routine daily traffic. | 4 threads | 200 ops | < 25.0 ms | Error rate > 2.0% |
| **Workload C: Peak Load** | Evaluates resource saturation and queue dynamics during peak hiring spikes. | 8 threads | 400 ops | < 35.0 ms | Error rate > 3.0% |
| **Workload D: Stress Test** | Pushes concurrency beyond design targets to determine graceful degradation and recovery. | 32 threads | 2,500 ops | < 75.0 ms | Error rate > 5.0% |
| **Workload E: Spike Test** | Tests sudden surge transitions (1 -> 16 concurrent workers) to assess thread queue absorption. | 16 threads | 300 ops | < 50.0 ms | Error rate > 5.0% |
| **Workload F: Soak Test** | Evaluates long-running memory endurance, detecting memory leaks or GC degradation. | 4 threads | 500 ops | < 30.0 ms | Heap growth > 500 MB |
| **Workload G: Concurrency Contention** | Evaluates atomic quota limits, race-condition defenses, and idempotency key uniqueness. | 12 threads | 300 ops | < 20.0 ms | Race or over-quota failure |

---

## 3. Representative End-to-End User Journeys

### 3.1 Candidate Journey (`CANDIDATE_JOURNEY`)
1. **Authentication**: In-memory JWT bearer token validation.
2. **Profile Retrieval**: Fetch candidate skills, years of experience, and resume metadata.
3. **Job Discovery**: Execute multi-facet search query with location, workplace (Remote/Hybrid), and salary range filtering.
4. **Job Detail**: Retrieve dynamic application schema and question constraints.
5. **Recommendation Scoring**: Fetch candidate-to-job matching scores and skill-gap recommendations.
6. **Application Submission**: Validate dynamic form answers (`q_experience`, `q_notice_days`, `q_github`), verify candidate ledger idempotency, and serialize outbox event envelope.
7. **Notification Dispatch**: In-memory delivery confirmation.

### 3.2 Recruiter Journey (`RECRUITER_JOURNEY`)
1. **Authentication**: Recruiter role verification and tenant scope extraction.
2. **Dashboard Overview**: Query active job counts, application pipeline stages, and upcoming interview tallies.
3. **Job Creation & Quota Enforcement**: Atomic check against company subscription tier limits (Free: 5, Premium: 25, Pro: 100).
4. **Application Pipeline Review**: Filter candidates by review stage (`APPLIED`, `SCREENING`, `INTERVIEW`, `OFFER`).
5. **Candidate Stage Transition**: Advance candidate stage and trigger asynchronous notification event.
6. **Interview Scheduling**: Check calendar slot availability and reserve interview room.

### 3.3 Company Admin Journey (`COMPANY_ADMIN_JOURNEY`)
1. **Authentication**: SuperAdmin or Company Owner credential check.
2. **Tenant Overview**: Fetch company profile, verified badge status, and active hiring manager roster.
3. **Subscription & Entitlement**: Validate plan tier limits, active seats, and invoice reconciliation status.
4. **Usage Analytics**: Check monthly job posting consumption vs. allocated quota.
5. **Audit Logging**: Query administrative audit trail for compliance verification.

### 3.4 Search & Recommendation Journey (`SEARCH_RECOMMENDATION_JOURNEY`)
1. **Search Request**: Ingestion of free-text query string with multi-facet filters.
2. **Deep Pagination Clamping**: Enforces `Math.min(500, criteria.getPage())` and `Math.min(50, criteria.getSize())`.
3. **Relevance Re-Ranking**: Keyword matching across title, skills, and department facets.
4. **Explainability Scoring**: Generate matching breakdown percentages.

---

## 4. Mandatory Database Safety Invariants

```
================================================================================
CRITICAL SAFETY RULE: NEVER TARGET POSTGRESQL PORT 5432
================================================================================
1. Any WorkloadSpecification containing '5432' or 'jdbc:postgresql' in its targetUrl
   triggers an immediate SecurityException inside validateSafetyConstraints().
2. All database-dependent behaviors in performance tests use isolated in-memory
   fixtures, mocked repositories, or decoupled models.
3. Zero TCP socket connections were opened to localhost:5432 during testing.
================================================================================
```
