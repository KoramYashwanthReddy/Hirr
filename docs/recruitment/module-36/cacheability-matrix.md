# Recruitment Cacheability and Risk Matrix

## 1. Data Classification and Caching Decisions

| Data Category | Sensitivity | Tenant Scope | Cacheable? | TTL | Invalidation Trigger | Fallback Strategy |
|---|---|---|---|---|---|---|
| **Recruiter Dashboard Summary** | Low (Aggregated) | Tenant Isolated | **YES** | 120s ($\pm 10\%$) | `STAGE_CHANGED`, `APPLICATION_CREATED`, `FINAL_HIRING_CONFIRMED` | Database query |
| **Funnel Analytics (Historical)** | Low (Aggregated) | Tenant Isolated | **YES** | 180s ($\pm 10\%$) | Daily reconciliation, Stage transition | Database query |
| **Operational Bottlenecks** | Low (Counts) | Tenant Isolated | **YES** | 60s ($\pm 10\%$) | Requisition reassignment | Database query |
| **Public Job Overview** | Public | Global | **YES** | 300s ($\pm 10\%$) | `JOB_POSTING_UPDATED`, `JOB_POSTING_CLOSED` | Database query |
| **Candidate Resumes & PII** | High | Candidate/Tenant | **NO** | N/A | Never cached | Direct secure storage fetch |
| **Interviewer Scorecards & Ratings** | Restricted | Tenant/Interviewer | **NO** | N/A | Never cached | Direct DB fetch |
| **Offer Base & Variable Compensation**| High | Admin/Owner Only | **NO** | N/A | Never cached | Direct DB fetch under role check |
| **Authentication Tokens & Passwords** | Critical | Principal | **NO** (except blacklist) | Blacklist TTL | Logout / Revocation | Redis token store |
| **Recruitment Audit Logs** | Compliance | Immutable Tenant | **NO** | N/A | Never cached | Direct append-only DB query |

