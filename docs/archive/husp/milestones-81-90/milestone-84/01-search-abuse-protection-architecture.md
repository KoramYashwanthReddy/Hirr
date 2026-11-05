# HUSP Module 84: Search Abuse Detection and Intelligent Query Protection

## Document 01 — Search Abuse Protection Architecture & Defense-in-Depth Topology

---

### 1. Executive Summary & Purpose

The Hirr Unified Search Platform (HUSP) processes millions of complex recruitment queries across sensitive candidate profiles, job postings, compensation benchmarks, and tenant-isolated talent pools. Because recruitment search involves high-value Personally Identifiable Information (PII), proprietary compensation data, and heavy distributed compute across OpenSearch and PostgreSQL, search endpoints are prime targets for:
1. **Automated Scraping & Candidate Harvesting**: Mass scraping of talent profiles and resume data.
2. **Resource Exhaustion & DoS**: Intentional or accidental pathological queries that overload Lucene segments, JVM heap, and database connection pools.
3. **Data Enumeration & Cross-Tenant Probing**: Systematic ID, skill, or salary range iteration attempting to discover candidates across tenant boundaries or unlisted job postings.
4. **Deep Pagination & Dump Abuse**: Bypassing pagination bounds (`from + size > 10,000`) to extract entire candidate datasets.

**Module 84** establishes the **Search Abuse Detection and Intelligent Query Protection Subsystem**. This production-grade security architecture implements multi-signal behavioral risk scoring, sliding-window rate limiting, pathological AST complexity gating, graduated enforcement actions, Redis-backed distributed state management with fail-safe local fallback, and real-time governance visibility for platform administrators.

---

### 2. Defense-in-Depth Topology

```mermaid
flowchart TD
    subgraph ClientLayer [Inbound Search Invocations]
        RecruiterUI[Recruiter Web App]
        PublicAPI[Partner Search API]
        AdminConsole[Admin Search Studio]
        ScraperBot[Malicious Bot / Scraper]
    end

    subgraph ProtectionFilter [Layer 1: Edge Security & Rate Limiting Filter]
        ReqInterception[SearchAbuseProtectionFilter - @Order -10]
        IPRateLimiter[Sliding Window Token Bucket]
        ActorLimiter[Actor & Tenant Quotas]
        BlacklistCheck[Active Restriction Evaluator]
    end

    subgraph RedisCluster [Layer 2: Distributed State Store]
        RedisRateStore[(Redis Cluster - Multi-Region)]
        FallbackMemStore[(In-Memory Bounded Local Bucket - Fail-Safe)]
    end

    subgraph ASTComplexityGate [Layer 3: Query Complexity & Pathological AST Engine]
        ASTAnalyzer[SearchAbuseDetectionEngine]
        ClauseCounter[Clause & Term Density Validator]
        WildcardInspector[Leading Wildcard & Regex Gate]
        PaginationCeiling[Deep Pagination / Window Validator]
    end

    subgraph RiskScoringEngine [Layer 4: Multi-Signal Risk Classification]
        BehavioralScorer[Deterministic Risk Scorer]
        RiskLevels{Risk Level Classifier}
        Normal[NORMAL: Allow]
        LowRisk[LOW_RISK: Throttle / Delay]
        Suspicious[SUSPICIOUS: Challenge / Captcha]
        HighRisk[HIGH_RISK: Temporary Restriction]
        Confirmed[CONFIRMED_ABUSE: Permanent Block]
    end

    subgraph EnforcementPipeline [Layer 5: Graduated Enforcement & Incident Logging]
        ResponseHeaderInjection[X-Search-Protection & Rate Limit Headers]
        IncidentLogger[Auditable Security Incident Store]
        AdminDashboard[SuperAdmin Search Governance UI]
    end

    subgraph SearchCore [Downstream HUSP Infrastructure]
        QueryOrchestrator[HUSP Search Orchestrator]
        OpenSearchCluster[(OpenSearch Cluster)]
        PostgresDB[(PostgreSQL Database)]
    end

    ClientLayer --> ReqInterception
    ReqInterception --> BlacklistCheck
    BlacklistCheck -->|Active Restriction Found| BlockResponse[HTTP 403 Forbidden]
    BlacklistCheck -->|No Restriction| IPRateLimiter
    IPRateLimiter <--> RedisRateStore
    RedisRateStore -.->|Circuit Break / Partition| FallbackMemStore
    IPRateLimiter -->|Rate Exceeded| RateLimitResponse[HTTP 429 Too Many Requests]
    IPRateLimiter -->|Rate OK| ASTComplexityGate
    
    ASTComplexityGate --> ASTAnalyzer
    ASTAnalyzer --> ClauseCounter
    ASTAnalyzer --> WildcardInspector
    ASTAnalyzer --> PaginationCeiling
    
    ASTAnalyzer --> BehavioralScorer
    BehavioralScorer --> RiskLevels
    
    RiskLevels --> Normal
    RiskLevels --> LowRisk
    RiskLevels --> Suspicious
    RiskLevels --> HighRisk
    RiskLevels --> Confirmed
    
    Normal --> QueryOrchestrator
    LowRisk --> QueryOrchestrator
    Suspicious --> QueryOrchestrator
    HighRisk --> IncidentLogger
    Confirmed --> IncidentLogger
    
    IncidentLogger --> AdminDashboard
    QueryOrchestrator --> OpenSearchCluster
    QueryOrchestrator --> PostgresDB
```

---

### 3. Core Architectural Principles & Invariants

1. **Deterministic Rule Scoring (No Unpredictable AI Hallucinations in Enforcement)**:
   - Abuse scoring relies on deterministic behavioral and structural signals (request velocity, AST depth, clause counts, wildcard positions, pagination depths, and sequential scraping indicators).
   - Machine learning or LLMs must never be the sole gatekeeper for hard blocking legitimate recruiters.

2. **Server-Side Enforcement Invariant**:
   - Security controls and rate limits are enforced strictly on the server side (`SearchAbuseProtectionFilter` and `SearchAbuseProtectionService`).
   - Client-side input validation is solely an ergonomics layer to guide recruiters; zero trust is placed in frontend tokens or headers.

3. **Multi-Tenant Isolation & No Cross-Tenant Probing**:
   - Query filters automatically enforce tenant context (`tenant_id`).
   - Any query attempting to inject multi-tenant wildcards, circumvent tenant isolation clauses, or enumerate private candidate pools triggers an immediate `HIGH_RISK` incident and administrative alerting.

4. **Fail-Safe High Availability**:
   - Distributed rate limiting is backed by Redis. In the event of a Redis network partition, timeout, or node outage, the system automatically falls back to bounded in-memory sliding windows rather than failing open or throwing unhandled 500 exceptions.

5. **Operational Transparency & Reversible Actions**:
   - Every flagged anomaly produces an auditable `SearchSecurityIncident` recording client IP, user ID, tenant ID, full query representation, violated signals, calculated risk level, and applied enforcement action.
   - Administrative personnel can inspect incident telemetry and manually apply or release search restrictions with mandatory audit logging.

