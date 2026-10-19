# HIRRAPP — RECOMMENDATION ENGINE
# MODULE 08: USER INTEREST PROFILING & BEHAVIORAL INTENT ARCHITECTURE

**Platform:** HirrApp Enterprise Recruitment & Career Management Platform  
**Module:** 08 — Candidate & Recruiter Interest Profiling & Behavioral-Intent Modeling  
**Status:** COMPLETE (Production Ready & Verified)  
**Author:** Principal Software Architecture & Engineering Review  
**Date:** October 2026  

---

## 1. Architectural Overview & Context

Module 08 bridges raw behavioral telemetry (Module 07: User Activity, Interaction & Impression Tracking) and explicit customization (Module 06: User Recommendation Preferences) to generate **deterministic, explainable, and updatable interest vectors and behavioral intent states**.

Downstream recommendation engines (Module 09: Profile & Career Intelligence, Module 11: Personalized Job Feed, Module 13: Company Discovery, Module 14: Professional People, and Module 15: Skill Gap/Learning) consume these interest vectors rather than re-querying expensive full-history event tables on every feed request.

```mermaid
graph TD
    subgraph "Raw Behavioral & Preference Inputs"
        A1["Module 06: UserJobPreference<br/>(Titles, Work Modes, Locations, Categories)"]
        A2["Module 06: UserRecommendationPreference<br/>(Discovery Pace, Thresholds, Excluded Categories)"]
        A3["User Skills & Profile<br/>(Primary Skills, Industry, Headline)"]
        A4["Module 07: RecommendationActivity<br/>(Views, Clicks, Saves, Applies, Follows)"]
        A5["Module 07: RecommendationFeedback<br/>(Helpful, Dismiss, Not Relevant)"]
    end

    subgraph "Module 08: Core Processing Engine"
        B1["Deterministic Scoring Matrix<br/>(Event Weights + Anti-Spam Evidence Caps)"]
        B2["Time-Based Recency Decay<br/>(0-7d: 100%, 8-30d: 75%, 31-90d: 50%, >90d: 25%)"]
        B3["Rule: Explicit Preferences NEVER Decay<br/>(100% Constant Weight)"]
        B4["Behavioral Intent Classifier<br/>(Explainable, Privacy-Safe State Machine)"]
    end

    subgraph "Persistence & Caching Tier"
        C1["PostgreSQL: user_interest_profiles<br/>(Primary/Secondary Intent, Confidence, Top Vectors)"]
        C2["PostgreSQL: user_interest_dimensions<br/>(Normalized Scored Dimension Child Rows)"]
        C3["Redis Cache Layer<br/>(hirr:rec:profile:user:{userId} — TTL: 1h)"]
    end

    subgraph "Consumers & Downstream Engines"
        D1["REST API Endpoints<br/>(/api/v1/recommendations/profile/me, /intent, /refresh)"]
        D2["RecommendationInterestSignalProvider<br/>(Module 09, 11, 13, 14, 15 Downstream Engines)"]
    end

    A1 --> B1
    A2 --> B1
    A3 --> B1
    A4 --> B2
    A5 --> B1

    B1 --> B4
    B2 --> B4
    B3 --> B4

    B4 --> C1
    B4 --> C2
    C1 --> C3

    C1 --> D1
    C3 --> D1
    C1 --> D2
    C3 --> D2
```

---

## 2. Supported Interest Dimensions

The system categorizes user affinity across 9 explicit dimensions (`InterestDimension.java`):

| Dimension | Description | Typical Source Evidence |
| :--- | :--- | :--- |
| `JOB_CATEGORY` | Functional discipline or department | Explicit preference, job department on apply/view/save |
| `SKILL` | Technical and domain proficiencies | User skills, skills tagged in applied/saved jobs |
| `JOB_TITLE` | Professional title or target role | Desired titles from preferences, job posting titles |
| `INDUSTRY` | Business sector | User profile industry, hiring company sector |
| `LOCATION` | Geographical target | Preferred locations, job locations |
| `WORK_MODE` | Work mode arrangement | Preferred work modes (Remote, Hybrid, On-site) |
| `EMPLOYMENT_TYPE` | Contract or engagement terms | Full-time, Contract, Part-time |
| `COMPANY` | Followed or engaged employers | Followed companies, repeated job interactions |
| `RECOMMENDATION_CATEGORY`| Affinity toward recommendation types | Interaction counts across JOBS, SKILLS, COMPANIES, PEOPLE |

---

## 3. Strict Administrative Exclusion

In accordance with enterprise platform security rules:
* `ADMIN` and `SUPER_ADMIN` accounts are strictly excluded from personal candidate profiling and behavioral modeling.
* Any administrative invocation against `/api/v1/recommendations/profile/**` triggers an immediate `403 Forbidden` via `RecommendationSecurityValidator.assertUserNotAdmin(principal)`.
* Administrators do not accumulate interest profiles and are never suggested as recommendation candidates.
