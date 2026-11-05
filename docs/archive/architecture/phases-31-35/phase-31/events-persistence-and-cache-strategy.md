# Module 31 — Events, Persistence and Cache Strategy

## 1. Persistence Model

Module 31 prioritizes **stateless, deterministic on-demand calculation** combined with Redis caching, minimizing unnecessary database storage while guaranteeing low latency.

### Core Entities Reused
- `CandidateJobMatch`: Stores computed match scores and multi-factor breakdown when candidates are saved or matched against job requisitions.
- `RecruiterTask`: Stores recruiter workspace tasks and operational action tracking.
- `RecommendationFeedback`: Captures user interactions (`CLICK`, `DISMISS`, `SAVE`, `ACCEPT`, `REJECT`) to drive dismissal suppression and provide training/governance signals for Module 32.
- `RecommendationHistory`: Audit trail of recommendations generated for users over time.

---

## 2. Redis Caching Architecture

Caching is implemented to prevent redundant re-evaluations during high-frequency feed scrolling or dashboard loading:

```
hirr:rec:career-intel:user:{userId}
hirr:rec:actions:user:{userId}:comp:{companyId}:page:{p}:size:{s}:{hash}
hirr:rec:candidate-discovery:user:{userId}:comp:{companyId}:job:{jobId}:{filterHash}
hirr:rec:compat:user:{userId}:job:{jobId}
```

### Cache TTL & Invalidation Policy

| Cache Key Pattern | TTL | Cached Data | Invalidation Event Trigger |
| :--- | :---: | :--- | :--- |
| `hirr:rec:career-intel:user:{userId}` | 60 mins | `CareerIntelligenceSummaryDto` | Profile updated, skill added/removed, experience added. |
| `hirr:rec:actions:user:{userId}:comp:{companyId}:*` | 15 mins | `PageResponse<HiringActionRecommendationDto>` | Application status changed, interview completed, scorecard submitted. |
| `hirr:rec:candidate-discovery:*` | 60 mins | `PageResponse<CandidateRecommendationDto>` | Candidate profile updated, requisition modified, candidate dismissed. |
| `hirr:rec:compat:user:{userId}:job:{jobId}` | 60 mins | `JobCompatibilityResponseDto` | Candidate skills updated, job requirements modified. |

---

## 3. Event-Driven Cache Invalidation

When recruitment domain events occur upstream, the recommendation cache invalidation listener clears affected cache keys:

```mermaid
sequenceDiagram
    autonumber
    participant APP as Application Lifecycle
    participant IV as Interview Workflow
    participant OUTBOX as Transactional Outbox
    participant LIS as RecommendationEventListener
    participant REDIS as Redis Cache

    alt Application Status Changed
        APP->>OUTBOX: emit(APPLICATION_STAGE_CHANGED, appId, candidateId, companyId)
        OUTBOX->>LIS: onApplicationStageChanged()
        LIS->>REDIS: DEL hirr:rec:actions:user:*:comp:{companyId}:*
        LIS->>REDIS: DEL hirr:rec:compat:user:{candidateId}:*
    else Interview Completed
        IV->>OUTBOX: emit(INTERVIEW_COMPLETED, interviewId, companyId)
        OUTBOX->>LIS: onInterviewCompleted()
        LIS->>REDIS: DEL hirr:rec:actions:user:*:comp:{companyId}:*
    end
```

---

## 4. Cache Consistency Guarantees

1. **Non-Authoritative Cache**: Redis is strictly a performance acceleration cache. PostgreSQL remains the sole source of authoritative truth for candidate profiles, job postings, applications, interviews, and subscriptions.
2. **Safe Fallback**: If Redis experiences an outage, all operations fall back transparently to synchronous database evaluation without returning 500 errors to callers.
3. **No Cross-Tenant Cache Keys**: Recruiter keys always include `{companyId}`, ensuring that cache entries cannot collide across different tenant organizations.

