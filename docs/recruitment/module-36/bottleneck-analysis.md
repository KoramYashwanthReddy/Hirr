# Bottleneck Analysis and Prioritization

## 1. Prioritized Bottleneck Ranking

| Rank | Bottleneck Description | Impact | Regression Risk | Remediation |
|---|---|---|---|---|
| **P0** | Repeated Database Aggregations for Recruiter Dashboards | High CPU contention on PostgreSQL primaries under concurrent recruiter access | Low | Cache-Aside layer (`RecruitmentCacheService`) with 120s jittered TTL |
| **P1** | Date-Range Table Scans on `job_applications` | Slow funnel queries as application volume grows ($> 50\text{k}$ rows) | Low | Add composite index `idx_job_applications_comp_created` |
| **P2** | Unindexed `interview_evaluations` Lookups | High turnaround calculation latency on interview completions | Low | Add composite index `idx_interview_evaluations_submitted` |
| **P3** | Stale Cache Overwrite Risk & Stampedes | Inconsistent analytics or simultaneous mass cache regeneration | Medium | Event-driven invalidation via Module 30 consumer + $\pm 10\%$ TTL jitter |
| **P4** | Frontend Rapid Filter Polling | Duplicate network traffic and race conditions on UI response rendering | Low | Debounce input (250ms) + Request token sequencing |

## 2. Inadmissible Optimizations (Rejected)
- **Caching Candidate Resumes or Offer Compensation**: Rejected due to GDPR / equal pay sensitivity.
- **Unbounded In-Memory Fallback Caches**: Rejected due to JVM heap exhaustion risks.
- **Distributed Locks on Cache Read**: Rejected; simple Cache-Aside with bounded jitter delivers superior throughput without deadlock hazards.

