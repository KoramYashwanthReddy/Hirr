# Module 31 — Recommendation Service Architecture

## 1. Executive Summary

Module 31 implements the production-oriented recommendation capability for HirrApp, inaugurating Phase 7 (Recommendations and Automation) of the fixed 50-module microservices roadmap. Building directly on the foundational infrastructure from Modules 1–30, Module 31 introduces a transparent, explainable, and deterministic recommendation engine providing relevance scoring, career insights, candidate application next-step guidance, and recruiter next-best actions.

### Core Architectural Tenets
1. **Strict Non-AI Mandate**: HirrApp does not use artificial intelligence, large language models, embedding models, vector databases, or opaque machine learning heuristics. Every score and recommendation is derived strictly from transparent, deterministic rule engines and explicit attribute matching.
2. **Reproducibility & Policy Versioning**: All relevance scores are computed against documented policy versions (`v1.0-deterministic`). Given identical inputs and the same scoring policy version, the engine guarantees bit-level identical scores across any number of evaluations.
3. **Recruitment Domain Boundedness**: Entitlements are strictly bounded to the 8 canonical recruitment capabilities established in Modules 27–30 (`APPLICATION_PIPELINE`, `ADVANCED_SCREENING`, `INTERVIEW_SCHEDULING`, `INTERVIEW_EVALUATION_SCORECARDS`, `HIRING_DECISION_WORKFLOW`, `OFFER_MANAGEMENT`, `CANDIDATE_RECRUITER_MESSAGING`, `RECRUITMENT_ANALYTICS`). Zero job-posting quotas, job promotion, or ad placements.
4. **Subscription-Aware Entitlement Enforcement**: Recruiter-facing recommendations (such as candidate discovery and next-best actions) are gated through Module 30's `SubscriptionAwarePolicyService`. If an organization's subscription is inactive or lacks the necessary feature entitlement (`ADVANCED_SCREENING` or `HIRING_DECISION_WORKFLOW`), or if an administrative policy override is active, access is denied fail-closed.
5. **Multi-Tenant Isolation & Least Privilege**: Candidate recommendations and recruiter workflows operate in strictly partitioned security boundaries. Candidates cannot inspect recruiter scorecards or private hiring discussions; recruiters cannot access cross-tenant talent data without authorization.

---

## 2. End-to-End Architectural Topology

The following diagram illustrates the interaction between candidate profile data, recruitment workflow states, the deterministic scoring engine, subscription policy gates, and client presentation layers:

```mermaid
flowchart TD
    subgraph Clients ["Consumer Personas"]
        CAND["Candidate / Job Seeker"]
        REC["Recruiter / Hiring Manager"]
    end

    subgraph API_Layer ["Module 31 API Endpoints"]
        CAND_API["CandidateNextActionController\n(/api/v1/recommendations/candidate/*)"]
        REC_API["HiringActionRecommendationController\nCandidateDiscoveryController"]
    end

    subgraph Core_Engine ["Module 31 Recommendation Subsystem"]
        NBA_ENG["NextBestActionEngine"]
        SCORE_ENG["DeterministicRelevanceScoringEngine\n(Policy: v1.0-deterministic)"]
        INSIGHT_SVC["CandidateCareerInsightsService"]
    end

    subgraph Policy_Gate ["Module 30 Subscription Governance"]
        POL_SVC["SubscriptionAwarePolicyService\n(Category: RECOMMENDATION_ELIGIBILITY)"]
        M28_ENT["RecruitmentEntitlementEvaluationService"]
    end

    subgraph Canonical_Data ["Canonical Persistence & Cache"]
        DB_USER[("UserProfile, Skills, Experience, Preferences")]
        DB_RECRUIT[("JobApplications, Interviews, JobOffers")]
        CACHE[("Redis Cache (hirr:rec:*)")]
    end

    CAND --> CAND_API
    REC --> REC_API

    CAND_API --> NBA_ENG & INSIGHT_SVC & SCORE_ENG
    REC_API --> POL_SVC
    
    POL_SVC -->|Validate Subscription & Feature| M28_ENT
    POL_SVC -- "PERMITTED" --> NBA_ENG & SCORE_ENG
    POL_SVC -- "DENIED" --> DENY_RESP["403 Forbidden / Graceful Restriction"]

    NBA_ENG --> INSIGHT_SVC
    INSIGHT_SVC --> DB_USER & DB_RECRUIT
    SCORE_ENG --> DB_USER & DB_RECRUIT
    SCORE_ENG <--> CACHE
```

---

## 3. High-Level Subsystems

### 3.1 Deterministic Relevance Scoring Engine (`DeterministicRelevanceScoringEngineImpl`)
Computes normalized candidate-to-job compatibility across 5 weighted dimensions:
- Required Skills Match (40%)
- Preferred Skills Match (20%)
- Experience Range Compatibility (20%)
- Location & Work-Mode Alignment (10%)
- Employment-Type Alignment (10%)
Total score is bounded to `[0.0, 100.0]`. A version-controlled synonym dictionary standardizes equivalent terms (`java` <-> `core java`, `k8s` <-> `kubernetes`, `springboot` <-> `spring boot`).

### 3.2 Candidate Career Insights Engine (`CandidateCareerInsightsServiceImpl`)
Inspects verified user profile data, active applications, scheduled interviews, and pending offers to generate actionable, explainable insights (e.g., Profile Completeness, Skill Inventory Gaps, Upcoming Interview Reminders, and Formal Offer Notifications).

### 3.3 Next-Best-Action Rule Engine (`NextBestActionEngineImpl`)
Synthesizes candidate next-actions (e.g. `RESPOND_TO_OFFER`, `REVIEW_UPCOMING_INTERVIEW`, `COMPLETE_PROFILE`) and recruiter hiring actions (e.g. `REVIEW_APPLICATION`, `SUBMIT_SCORECARD`, `SCHEDULE_INTERVIEW`). Enforces Module 30 subscription-aware policies before exposing recruiter recommendations.

### 3.4 Candidate Recommendations Frontend Component (`candidate-recommendations.js`)
A lightweight, WCAG 2.1 AA accessible, vanilla JavaScript component providing real-time next-action alerts, career insight badges, and application next-step guidance for the user dashboard without any external SPA frameworks.

