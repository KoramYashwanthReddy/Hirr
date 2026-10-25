# RECOMMENDATION ENGINE MICROSERVICE BOUNDARY SPECIFICATION

**Service Identifier:** `hyrrapp-recommendation-service`  
**Aggregator Parent:** `services/pom.xml`  
**Runtime Port:** `8087`  
**Database Schema:** `hyrrapp_recommendation_db` (Isolated, Port 5432 Invariant)  
**Gateway Ingress:** `/api/v1/recommendations/**`, `/internal/v1/recommendations/**`  

---

## 1. Domain Ownership & Single-Writer Tables

The Recommendation Service has exclusive single-writer authority over the following domain tables:

```mermaid
erDiagram
    candidate_job_matches {
        bigint id PK
        bigint candidate_id
        bigint job_id
        numeric compatibility_score
        varchar compatibility_level
        numeric required_skills_coverage
        numeric preferred_skills_coverage
        int matched_skills_count
        int missing_skills_count
        text explanation
        timestamp calculated_at
        timestamp updated_at
    }

    user_saved_jobs {
        bigint id PK
        bigint user_id
        bigint job_id
        timestamp created_at
    }

    user_recommendation_preferences {
        bigint id PK
        bigint user_id UK
        varchar discovery_pace
        boolean include_remote_outside_country
        boolean notify_on_high_confidence_match
        int min_match_score_threshold
        varchar preferred_job_types
        varchar preferred_locations
        varchar excluded_categories
        bigint version
        timestamp created_at
        timestamp updated_at
    }

    recommendation_feedback {
        bigint id PK
        bigint user_id
        varchar category
        bigint target_id
        varchar feedback_type
        varchar reason
        varchar tracking_id
        bigint company_id
        boolean is_active
        timestamp dismissed_at
        timestamp expires_at
        timestamp created_at
    }

    recommendation_impressions {
        bigint id PK
        bigint user_id
        varchar category
        bigint target_id
        varchar tracking_id
        int position
        bigint dwell_time_ms
        varchar idempotency_key
        varchar source_placement
        timestamp created_at
    }

    recommendation_activities {
        bigint id PK
        bigint user_id
        varchar activity_type
        varchar category
        bigint target_id
        varchar tracking_id
        int position
        bigint dwell_time_ms
        varchar source_placement
        varchar metadata
        varchar idempotency_key
        timestamp created_at
    }

    user_learning_objectives {
        bigint id PK
        bigint user_id
        bigint skill_id
        varchar skill_name
        varchar target_role
        varchar status
        varchar priority
        varchar notes
        timestamp target_completion_date
        timestamp completed_at
        timestamp created_at
        timestamp updated_at
    }

    user_interest_profiles {
        bigint id PK
        bigint user_id UK
        varchar primary_intent
        varchar secondary_intent
        int intent_confidence
        varchar intent_explanation
        varchar top_skills
        varchar top_job_titles
        varchar top_industries
        timestamp last_calculated_at
    }
```

---

## 2. Service Architecture and Boundaries

```
                           ┌────────────────────────────────────────┐
                           │      HirrApp API Gateway (:8080)       │
                           │   /api/v1/recommendations/**           │
                           └──────────────────┬─────────────────────┘
                                              │ (JWT + Correlation ID)
                                              ▼
                    ┌──────────────────────────────────────────────────┐
                    │      hyrrapp-recommendation-service (:8087)      │
                    │                                                  │
                    │  [Security Filter & Principal Resolution]        │
                    │  [Candidate-to-Job Matching Engine]              │
                    │  [Personalized Job Recommendation Feed]          │
                    │  [Recruiter Requisition Candidate Scoring]       │
                    │  [Recommendation Feedback & Saved Jobs]          │
                    │  [Impression & Activity Telemetry Capture]       │
                    │  [Skills Gap & Learning Objectives Engine]       │
                    │  [Redis Caching & Invalidation Layer]            │
                    │  [Domain Event Ingestion & Inbox Deduplication]  │
                    └────────────┬─────────────────────────┬───────────┘
                                 │                         │
                  (Read/Write)   │                         │  (Cache / Events)
                                 ▼                         ▼
            ┌──────────────────────────────┐       ┌──────────────────────┐
            │   Autonomous Database        │       │  Redis Cache Layer   │
            │  (candidate_job_matches,     │       │  & Kafka Event Ingestion
            │   user_saved_jobs,           │       │  (job-events,        │
            │   recommendation_feedback,   │       │   profile-events)    │
            │   user_preferences, etc.)    │       │                      │
            └──────────────────────────────┘       └──────────────────────┘
```

---

## 3. Candidate-to-Job Matching Engine Contract

The core matching engine implements the 7-dimension scoring breakdown:

```json
{
  "jobId": 101,
  "jobTitle": "Senior Backend Engineer",
  "companyName": "Acme Cloud Corp",
  "compatibilityScore": 87.5,
  "compatibilityLevel": "EXCELLENT_MATCH",
  "requiredSkillsCoverage": 90.0,
  "preferredSkillsCoverage": 80.0,
  "matchedRequiredSkills": ["Java", "Spring Boot", "PostgreSQL"],
  "missingRequiredSkills": ["Kubernetes"],
  "matchedPreferredSkills": ["Kafka", "Redis"],
  "missingPreferredSkills": ["Terraform"],
  "dimensionScores": [
    { "dimensionName": "Required Skills", "score": 31.5, "maxScore": 35.0, "description": "Core technical competencies required by the hiring team" },
    { "dimensionName": "Preferred Skills", "score": 12.0, "maxScore": 15.0, "description": "Complementary and modern framework capabilities" },
    { "dimensionName": "Experience Alignment", "score": 15.0, "maxScore": 15.0, "description": "Recorded 6.0 years experience against SENIOR seniority level." },
    { "dimensionName": "Role & Seniority", "score": 10.0, "maxScore": 10.0, "description": "Alignment between job title, candidate profile headline, and target roles." },
    { "dimensionName": "Qualifications", "score": 10.0, "maxScore": 10.0, "description": "Academic qualifications match engineering degree requirements." },
    { "dimensionName": "Career Preferences", "score": 5.0, "maxScore": 10.0, "description": "Evaluated against employment type and job category preferences." },
    { "dimensionName": "Location & Arrangement", "score": 4.0, "maxScore": 5.0, "description": "Evaluated work arrangement (Remote/Hybrid/Onsite) and geographic preferences." }
  ],
  "keyStrengths": [
    "Direct match on core requirements: Java, Spring Boot, PostgreSQL",
    "Strong career tenure (6.0 years) matches the stated seniority expectations."
  ],
  "skillGapsToAddress": [
    "Kubernetes is a primary job requirement not currently evidenced on your profile."
  ],
  "overallExplanation": "Strong match for Senior Backend Engineer at Acme Cloud Corp based on 3 of 4 required skills and senior experience level."
}
```

---

## 4. Invariant Database Safety Rule

> [!CAUTION]
> **Zero Port 5432 Connection:** Under NO circumstances may `hyrrapp-recommendation-service` connect to, query through SQL, migrate, seed, or test against PostgreSQL on port 5432. All tests must execute against isolated in-memory test databases (`jdbc:h2:mem:recommendation_test_db;MODE=PostgreSQL`).
