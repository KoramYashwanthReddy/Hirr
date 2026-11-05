# MODULE 38 — CAREER INTELLIGENCE, SKILL-GAP ANALYSIS & RECOMMENDATION ANALYTICS AUDIT

**Date:** October 2026  
**Auditor:** Principal Software Architect, Senior Java 21 Engineer, Enterprise QA Engineer  
**Scope:** Career intelligence, candidate skill inventory, job-specific skill-gap analysis, career readiness indicators, personalized learning recommendations, career trend analytics, recommendation effectiveness analytics, and UI integration.  
**Service Target:** `services/hyrrapp-recommendation-service` (Port 8087)  
**Gateway Integration:** `services/hyrrapp-gateway` (Port 8080)  

---

## 1. Executive Summary

This pre-implementation audit investigates the existing career intelligence and recommendation analytics assets in HirrApp across the modular monolith and the newly extracted microservice `hyrrapp-recommendation-service` (Module 37).

The primary objective is to migrate, complete, and harden:
1. **Candidate Skill Inventory & Normalization:** Candidate-declared skills, proficiency levels, years of experience, evidence attribution, and normalized canonical skill naming.
2. **Job-Specific Skill-Gap Analysis:** Deterministic comparison distinguishing matching skills, missing required skills, partially supported skills, matching preferred skills, and missing preferred skills.
3. **Career Readiness Indicators:** Transparent mathematical calculation grounded in required-skill coverage, proficiency alignment, and experience without hallucinated or opaque score predictions.
4. **Personalized Learning & Career Development Suggestions:** Actionable skill-development sequences, project suggestions, and full learning objective lifecycle management.
5. **Skill Demand & Career Trend Analytics:** Frequency-ranked skill demand across active job postings, emerging skills, and top co-occurring skill pairs.
6. **Recommendation Effectiveness Analytics:** Funnel telemetry (generated, delivered, viewed, saved, application starts, applications submitted, conversion rates) broken down by algorithm version and reporting windows.
7. **Multi-Role Dashboards & Frontend Integration:** Candidate career growth view, recruiter/company talent demand analytics, and administrative recommendation health metrics.
8. **Independent Deployability:** Establishing build, runtime, configuration, persistence, and security autonomy within `hyrrapp-recommendation-service`.

---

## 2. Existing Codebase Inventory

### 2.1 Monolith Components (`src/main/java/com/hyrrapp/modules/recommendation`)
* **`CareerIntelligenceService.java` & `CareerIntelligenceServiceImpl.java`:**
  * Coupled to 10 monolith repositories (`UserRepository`, `UserProfileRepository`, `UserExperienceRepository`, `UserEducationRepository`, `UserCertificationRepository`, `UserCareerGoalRepository`, `UserJobPreferenceRepository`, `SkillRepository`, `UserSkillRepository`, `JobPostingRepository`).
  * Direct cross-domain JPA joins that violate microservice boundaries.
* **`CareerIntelligenceController.java`:**
  * Exposed `/api/v1/recommendations/career-intelligence/**`.
  * Included endpoints for `/me`, `/skills`, `/skills/{id}`, and `/jobs/{jobId}/match`.
* **`CareerIntelligenceSummaryDto.java` & `SkillMatchResultDto.java`:**
  * Structured DTOs defining user skill lists and job skill match breakdowns.

### 2.2 Recommendation Service Foundation (`services/hyrrapp-recommendation-service`)
* **`SkillGapService.java` & `SkillGapServiceImpl.java`:**
  * Seed implementation for `/api/v1/recommendations/skills/gap`, `/recommendations`, `/objectives`.
  * Lacked deep job-specific skill-gap comparisons, candidate skill inventory persistence, dynamic readiness scoring, and market demand analytics.
* **`RecommendationTrackingService.java` & `RecommendationTrackingServiceImpl.java`:**
  * Ingested impressions (`recommendation_impressions`) and activities (`recommendation_activities`).
  * Lacked aggregate reporting queries, funnel conversion calculations, and algorithm version comparison.
* **Database Schema (`schema.sql`):**
  * Tables present: `candidate_job_matches`, `user_saved_jobs`, `user_recommendation_preferences`, `recommendation_feedback`, `recommendation_impressions`, `recommendation_activities`, `user_learning_objectives`, `user_interest_profiles`, `user_interest_dimensions`, `recruiter_tasks`, `inbox_events`.
  * Genuinely missing tables:
    * `candidate_skills` / `user_skills`: For candidate skill inventory with proficiency, evidence, and verification status.
    * `career_readiness_snapshots`: For audit-trailed career readiness evaluations and job-specific skill gap histories.
    * `recommendation_metric_aggregates`: For pre-aggregated funnel analytics across reporting windows (7d, 30d, 90d, all-time) and algorithm versions.
    * `skill_market_trends`: For platform-wide and company-specific skill demand frequencies.

### 2.3 Frontend Integration
* **`src/main/resources/static/app/user/career-growth/`:**
  * Full 4-file UI: `career-growth.html`, `career-growth.css`, `career-growth.js`, `career-growth.api.js`.
  * Calls `/api/v1/recommendations/skills/gap`, `/api/v1/recommendations/skills/recommendations`, `/api/v1/recommendations/skills/objectives`, `/api/v1/recommendations/skills/progress`.
  * Need to ensure complete contract compatibility so that the candidate UI functions seamlessly.

---

## 3. Gap Analysis & Proposed Implementation

| Capability | Current State | Required State in Module 38 | Action |
|---|---|---|---|
| **Skill Inventory** | Monolith JPA coupled to `UserSkill` | Standalone `CandidateSkill` entity in Recommendation Service with proficiency, years exp, verification status | Create entity, repository, service & controller endpoints |
| **Job-Specific Skill Gap** | Hardcoded mock in `SkillGapServiceImpl` | Real deterministic comparison of candidate skills vs job required & preferred skills | Implement algorithm with gap classification & evidence notes |
| **Career Readiness Score** | Static score (78.5) | Dynamic formula: `(RequiredCoverage * 0.45) + (PreferredCoverage * 0.20) + (ProficiencyAlignment * 0.20) + (ExperienceAlignment * 0.15)` | Implement transparent calculation with boundary & insufficient-data handling |
| **Learning Recommendations** | Hardcoded 5 skills | Context-aware prioritized missing skills, prerequisite mapping, project ideas | Implement intelligent recommendation generator |
| **Learning Objectives Progress** | Missing `/progress` endpoint | Full CRUD + `/progress` summary (completion rate, planned/in-progress/completed counts) | Add `/progress` method to service & controller |
| **Skill Demand & Trends** | Absent in microservice | Aggregation of top in-demand skills, emerging skills, and co-occurrences | Add `SkillTrendService` and `/api/v1/career-intelligence/trends/**` |
| **Recommendation Analytics** | Only raw event storage | Funnel analytics: delivery rate, view rate, save rate, application conversion rate by version & window | Add `RecommendationAnalyticsService` & `/api/v1/career-intelligence/analytics/**` |
| **Company/Recruiter Analytics** | Absent | Aggregated company job skill demand and applicant skill gap summaries | Add company-scoped analytics endpoint with tenant security |
| **Gateway Routing** | Routed `/api/v1/recommendations/**` | Ensure `/api/v1/career-intelligence/**` and `/api/v1/recommendations/career-intelligence/**` are cleanly routed | Update Gateway registry & security |

---

## 4. Service Boundary Decision (Phase 5)

Per Phase 5 of the specification:
*"Establish whether career intelligence and recommendation analytics already belong to an existing service or whether a distinct deployable service is justified by the existing architecture. Do not create an additional service simply because this module has a separate number. If career intelligence and analytics already belong to a suitable service, extend that service."*

**Architectural Decision:**
Career intelligence, skill-gap analysis, learning objectives, and recommendation analytics are subdomains of the **Recommendation & Matching Engine**. They directly consume recommendation telemetry (`recommendation_impressions`, `recommendation_activities`, `candidate_job_matches`, `user_saved_jobs`) and candidate skill profiles.
Therefore, these capabilities will be housed directly within **`services/hyrrapp-recommendation-service` (Port 8087)**.
This preserves high cohesion, avoids unnecessary network hops for telemetry aggregation, and prevents the anti-pattern of microservice fragmentation.

---

## 5. PostgreSQL Safety Invariant

**MANDATORY:**
**Zero connections, queries, schema modifications, or test executions against PostgreSQL port 5432.**
All persistence testing will execute against an isolated in-memory H2 database in PostgreSQL mode (`jdbc:h2:mem:recommendation_test_db;MODE=PostgreSQL`). Architecture unit tests will continuously scan the codebase to enforce zero port 5432 references.
