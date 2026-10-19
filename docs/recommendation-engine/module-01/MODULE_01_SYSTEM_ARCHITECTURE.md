# MODULE 01 — HIRRAPP RECOMMENDATION ENGINE SYSTEM ARCHITECTURE

**Platform:** HirrApp Enterprise Recruitment & Career Management Platform  
**Module:** 01 — Recommendation Engine Architecture & Existing Codebase Audit  
**Status:** COMPLETE (Audited & Verified)  
**Author:** Principal Software Architecture & Engineering Review  
**Date:** October 2026  

---

## 1. System Context & Overview

The HirrApp Recommendation Engine is an intelligent discovery and matchmaking subsystem designed to deliver personalized, explainable recommendations across all non-administrative enterprise user roles.

The engine integrates seamlessly with existing domain modules:
* User & Profiles (`com.hyrrapp.modules.user`)
* Job Postings & Applications (`com.hyrrapp.modules.superadmin`, `com.hyrrapp.modules.application`)
* Recruiter & Hiring Manager Pipelines (`com.hyrrapp.modules.recruiter`, `com.hyrrapp.modules.hiringmanager`)
* Interviews & Scheduling (`com.hyrrapp.modules.interview`, `com.hyrrapp.modules.calendar`)
* Follows & Social Graph (`com.hyrrapp.modules.follow`)
* Caching & Invalidation (`com.hyrrapp.config.redis`)
* Outbox Events & Notifications (`com.hyrrapp.modules.eventbus`, `com.hyrrapp.modules.notification`)

```mermaid
graph TB
    subgraph Clients["Client Layer (HTML5 / Vanilla ES6+ JS)"]
        JobSeekerUI["Job Seeker UI<br/>(/app/user/jobs, /network)"]
        RecruiterUI["Recruiter UI<br/>(/app/recruiter/candidates)"]
        HiringManagerUI["Hiring Manager UI<br/>(/app/hiring-manager)"]
        InterviewerUI["Interviewer UI<br/>(/app/interviewer)"]
    end

    subgraph Security["Security & Routing Layer"]
        RateLimit["RateLimitingFilter"]
        Correlation["CorrelationFilter"]
        JwtFilter["JwtAuthenticationFilter"]
        SecCheck{"Security & Role Check"}
        AdminBlock["Block SUPER_ADMIN / ADMIN<br/>(403 Forbidden)"]
    end

    subgraph RecEngine["Recommendation Engine Core (com.hyrrapp.modules.recommendation)"]
        RecController["Recommendation Controllers"]
        Orchestrator["Recommendation Orchestration Service"]
        Strategies["Category Strategies<br/>(Job, Candidate, Company, People, Skill, Action)"]
        Scoring["Deterministic Scoring & Ranking Engine"]
        Explainer["Recommendation Explainer Engine"]
    end

    subgraph Infrastructure["Infrastructure & Data Layer"]
        RedisCache[("Redis Cache<br/>(Lettuce / Fallback)")]
        PostgresDB[("PostgreSQL 15+<br/>(Domain Entities)")]
        Outbox["Transactional Outbox<br/>(OutboxEvent / EventBus)"]
    end

    JobSeekerUI --> RateLimit
    RecruiterUI --> RateLimit
    HiringManagerUI --> RateLimit
    InterviewerUI --> RateLimit

    RateLimit --> Correlation --> JwtFilter --> SecCheck
    SecCheck -- "ADMIN / SUPER_ADMIN" --> AdminBlock
    SecCheck -- "Authorized Role" --> RecController

    RecController --> Orchestrator
    Orchestrator <--> RedisCache
    Orchestrator --> Strategies
    Strategies --> PostgresDB
    Strategies --> Scoring
    Scoring --> Explainer
    Explainer --> RecController
    Orchestrator -.-> Outbox
```

---

## 2. Recommendation Request Lifecycle

Every recommendation query executes through a strictly sequenced, observable pipeline:

```mermaid
sequenceDiagram
    autonumber
    actor Client as Role-Specific UI
    participant Sec as Spring Security Chain
    participant Ctrl as RecommendationController
    participant Cache as CacheService (Redis)
    participant Orch as RecommendationOrchestrator
    participant Strat as CategoryStrategy
    participant Repo as Domain Repositories
    participant Rank as Scoring & Ranking Engine
    participant Expl as Explainer Engine

    Client->>Sec: GET /api/v1/recommendations/jobs?page=0&size=10 (Bearer JWT)
    Sec->>Sec: Validate JWT, Authenticate Principal
    Sec->>Sec: Verify Role (USER allowed, ADMIN blocked)
    Sec->>Ctrl: Dispatch to controller with UserPrincipal
    
    Ctrl->>Orch: getRecommendations(USER, userId, category, pageable)
    Orch->>Cache: get("hirr:rec:jobs:user:42:p0")
    
    alt Cache Hit
        Cache-->>Orch: Return cached PageResponse<JobRecommendationDto>
        Orch-->>Ctrl: Return cached response
    else Cache Miss
        Orch->>Strat: executeStrategy(userPrincipal, filters, pageable)
        Strat->>Repo: Fetch Candidates (Eligible active jobs, user preferences, skills)
        Repo-->>Strat: Raw Candidate Entities
        
        Strat->>Strat: Eligibility Filtering (Exclude applied, blocked, closed jobs)
        Strat->>Rank: scoreAndRank(userSignals, candidateEntities)
        Rank-->>Strat: Ranked items with raw match weights
        
        Strat->>Expl: generateExplanations(rankedItems, userSignals)
        Expl-->>Strat: Enriched DTOs with "Shares 4 skills", "Matches target salary", etc.
        
        Strat-->>Orch: Formatted PageResponse<T>
        Orch->>Cache: set("hirr:rec:jobs:user:42:p0", response, 600s)
        Orch-->>Ctrl: Return fresh response
    end
    
    Ctrl-->>Client: 200 OK (ApiResponse<PageResponse<T>>)
```

---

## 3. Core Component Architecture

The recommendation engine is structured into five focused, testable tiers:

### 3.1 API Tier (`com.hyrrapp.modules.recommendation.controller`)
* Exposes versioned REST endpoints under `/api/v1/recommendations/`.
* Enforces HTTP method conventions (`GET` for feeds, `POST` for feedback/dismissals, `PUT` for preferences).
* Uses `@AuthenticationPrincipal UserPrincipal` for identity resolution.
* Explicitly forbids `SUPER_ADMIN` and `ADMIN` access.

### 3.2 Orchestration Tier (`com.hyrrapp.modules.recommendation.service`)
* Central entry point: `RecommendationOrchestratorService`.
* Handles cache lookup and write-back with standard TTLs.
* Dispatches requests to the appropriate `RecommendationStrategy` implementation using the Strategy Pattern based on requested `RecommendationCategory`.
* Intercepts errors and provides graceful fallback (e.g. chronological fallback if personalization data is sparse).

### 3.3 Strategy Tier (`com.hyrrapp.modules.recommendation.strategy`)
Each recommendation category implements a uniform interface:
```java
public interface RecommendationCategoryStrategy<T> {
    RecommendationCategory getCategory();
    boolean supportsRole(Role role);
    PageResponse<T> recommend(UserPrincipal principal, RecommendationQueryCriteria criteria, Pageable pageable);
}
```
* `JobRecommendationStrategy`: Recommends jobs to job seekers matching `UserJobPreference` and `UserSkill`.
* `SimilarJobStrategy`: Recommends jobs similar to a currently viewed job posting.
* `CompanyRecommendationStrategy`: Recommends companies actively hiring or matching industry interests.
* `PeopleRecommendationStrategy`: Recommends professional connections and recruiters.
* `CandidateDiscoveryStrategy`: Recommends candidates to recruiters based on job requisition requirements.
* `HiringActionStrategy`: Recommends pending recruiter/hiring manager actions (unreviewed candidates, overdue feedback).
* `InterviewPrepStrategy`: Recommends preparation materials and evaluation guidelines for interviewers.

### 3.4 Ranking & Scoring Engine (`com.hyrrapp.modules.recommendation.ranking`)
* Computes deterministic, auditable match scores (0–100 scale).
* Scoring weights are configurable via application properties (no hardcoded magic numbers).
* Signals evaluated:
  * **Explicit Profile Signals:** Required skills vs. user verified skills, target locations, job category, work mode (remote/hybrid/onsite), experience level.
  * **Implicit Behavioral Signals:** Recent applications, company follows, search query history.
  * **Negative Signals:** Already applied jobs, rejected applications, dismissed cards, blocked users/companies.

### 3.5 Explainer Engine (`com.hyrrapp.modules.recommendation.explanation`)
* Translates mathematical match vectors into user-friendly explanation strings:
  * `"94% Match • Matches your preferred location (Bengaluru) & skills (Java, Spring Boot)"`
  * `"Recommended because you follow Google"`
  * `"Shares 3 verified skills in your target track"`
  * `"Requisition deadline approaching in 2 days"`

---

## 4. Caching & Invalidation Architecture

Recommendations are computationally intensive and must leverage HirrApp's existing Redis infrastructure:

```mermaid
graph LR
    subgraph MutationEvents["Domain Mutation Events"]
        JobPrefUpdate["User Updates Job Preferences"]
        NewJob["Recruiter Posts New Job"]
        ApplyJob["User Applies for Job"]
        FollowEntity["User Follows Company / User"]
        DismissRec["User Dismisses Recommendation"]
    end

    subgraph Invalidation["Cache Invalidation Engine"]
        EvictUserRec["Evict hirr:rec:*:user:{userId}:*"]
        EvictCompanyRec["Evict hirr:rec:*:comp:{compId}:*"]
        EvictJobRec["Evict hirr:rec:*:job:{jobId}:*"]
    end

    subgraph RedisCache["Redis Cache Storage"]
        CacheKeys[("hirr:rec:jobs:user:42<br/>hirr:rec:cand:job:10<br/>hirr:rec:people:user:42")]
    end

    JobPrefUpdate --> EvictUserRec
    ApplyJob --> EvictUserRec
    DismissRec --> EvictUserRec
    FollowEntity --> EvictUserRec
    NewJob --> EvictCompanyRec

    EvictUserRec --> CacheKeys
    EvictCompanyRec --> CacheKeys
    EvictJobRec --> CacheKeys
```

### 4.1 Key Naming Conventions
* Job recommendations: `hirr:rec:jobs:user:{userId}:p{page}` (TTL: 10m)
* Similar job recommendations: `hirr:rec:similar-jobs:job:{jobId}:p{page}` (TTL: 1h)
* Company recommendations: `hirr:rec:companies:user:{userId}:p{page}` (TTL: 30m)
* Recruiter candidate discovery: `hirr:rec:candidates:comp:{compId}:job:{jobId}:p{page}` (TTL: 5m)
* Interviewer recommendations: `hirr:rec:interviews:user:{userId}:p{page}` (TTL: 15m)

---

## 5. Event-Driven Architecture & Integration Triggers

The recommendation engine integrates with the existing transactional outbox (`outbox_events` table) and [EventBusService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/eventbus/EventBusService.java).

1. **Inbound Triggers:**
   * When an `APPLICATION_SUBMITTED` event occurs, the engine triggers cache invalidation for the applicant and records a negative filter for that specific job posting.
   * When a `JOB_POSTING_CREATED` event occurs, the engine notifies interested job seekers whose `JobAlert` or `UserJobPreference` criteria closely match.
2. **Outbound Triggers:**
   * When high-confidence candidate matches (>90%) are detected for an urgent requisition, the engine publishes a `CANDIDATE_RECOMMENDATION_MATCHED` event, enabling instant notifications to recruiters via WebSocket and email.

---

## 6. Resilience, Graceful Degradation & Failure Handling

* **Redis Unavailability:** If Redis goes down, `CacheService` delegates to in-memory fallback or bypasses caching directly to the database. The system logs a warning but never fails a user request.
* **Cold-Start Users (No Preferences or Skills):** If a job seeker has empty profile attributes, the engine falls back to trending, highly-viewed active jobs in the candidate's geographic region, prompting the user to complete their preferences.
* **Sparse Candidate Pools:** If a recruiter filters a niche skill combination that yields zero candidates, the engine automatically relaxes secondary constraints (e.g. location or work mode) and returns adjacent matches with explicit explanation ("No exact local matches; showing remote candidates with 100% skill match").
* **Timeout Protection:** Repository queries and recommendation scoring operations have a strict execution budget (max 250ms per recommendation query).

---

## 7. Security, Privacy & Boundary Governance

1. **Zero-Trust Identity Resolution:** Client-supplied user IDs or company IDs are never trusted. Identity is extracted solely from the cryptographically verified JWT in `UserPrincipal`.
2. **Candidate Privacy Shield:** Candidates who have set `publicVisibility = false` or marked their profile as non-searchable are filtered out of recruiter discovery feeds unless they have directly submitted an active application to that company.
3. **Mutual Blocking Protection:** If either user has blocked the other in [BlockRepository](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/follow/repository/BlockRepository.java), neither will ever appear in people recommendations, candidate recommendations, or network discovery feeds.
4. **Data Minimization in Logs:** Logs must never output personally identifiable candidate information (PII), full resumes, or contact details; only numeric aggregate IDs and score metrics are logged.
