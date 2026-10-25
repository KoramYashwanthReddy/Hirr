# MODULE 38 — CAREER INTELLIGENCE, SKILL-GAP ANALYSIS & RECOMMENDATION ANALYTICS IMPLEMENTATION

**Date:** October 2026  
**Module:** Module 38  
**Service:** `services/hyrrapp-recommendation-service` (Port 8087)  
**Aggregator:** `services/pom.xml`  

---

## 1. Architectural Overview & Domain Boundaries

Module 38 enhances the Recommendation and AI Matching domain by implementing enterprise-grade **Career Intelligence, Skill-Gap Analysis, and Recommendation Analytics**. 

In alignment with Phase 5 of the architecture evolution guidelines, these capabilities are housed within `hyrrapp-recommendation-service` rather than establishing an artificial, highly-fragmented microservice. This maximizes operational coherence by colocating career telemetry analysis with the recommendation generation engine.

```
                              [API Gateway (:8080)]
                                        │
           ┌────────────────────────────┴────────────────────────────┐
   /api/v1/career-intelligence/**                     /api/v1/recommendations/skills/**
           │                                                         │
           └────────────────────────────┬────────────────────────────┘
                                        ▼
                   [Recommendation & Intelligence Service (:8087)]
                                        │
     ┌──────────────────┬───────────────┴───────────────┬──────────────────┐
     ▼                  ▼                               ▼                  ▼
[Skill Inventory] [Skill Gap Engine]         [Career Readiness]    [Funnel Analytics]
- Canonical Maps  - Missing Required vs Pref  - Transparent Formula - Gen/Deliv/View/Apply
- Category Guess  - Partial Evidence Flags   - Multi-Dimension     - Multi-Window (7d..All)
     │                  │                               │                  │
     └──────────────────┴───────────────┬───────────────┴──────────────────┘
                                        ▼
                         [Recommendation Database]
                       (Zero Port 5432 Invariant)
```

---

## 2. Core Subsystems Implemented

### 2.1 Skill Inventory & Normalization Subsystem
* **`CandidateSkillNormalizationService`:**
  * Handles synonym mapping: `k8s` -> `Kubernetes`, `reactjs` -> `React`, `aws` -> `AWS`, `springboot` / `spring-boot` -> `Spring Boot`, `postgres` -> `PostgreSQL`, `kafka` -> `Apache Kafka`.
  * Normalizes punctuation, hyphens, and whitespace variations.
  * Infers `SkillCategory` (`TECHNICAL`, `FRAMEWORK`, `DATABASE`, `CLOUD_DEVOPS`, `ARCHITECTURE`, `METHODOLOGY`, `SOFT_SKILL`).
* **`CandidateSkillInventoryService`:**
  * Candidate skills CRUD with single-writer authority over `candidate_skills`.
  * Automatically assigns `EVIDENCE_SUPPORTED` verification status when evidence sources are provided, otherwise `DECLARED`.

### 2.2 Deterministic Skill-Gap Analysis Engine
* **`CareerIntelligenceServiceImpl` (`analyzeJobSkillGap`):**
  * Compares candidate skills against job requirements.
  * Segregates matching skills into `matchedRequiredSkills` and `matchedPreferredSkills`.
  * Flags `missingRequiredSkills` and `missingPreferredSkills`.
  * Detects `partiallySupportedSkills` (e.g. candidate has Beginner proficiency where job expects Intermediate/Advanced).
  * Safely returns `INSUFFICIENT_DATA` when job postings lack structured requirements.
  * Persists point-in-time evaluation snapshots to `career_readiness_snapshots`.

### 2.3 Transparent Career Readiness Calculation
* **Mathematical Formula:**
  $$\text{ReadinessScore} = (\text{RequiredCoverage} \times 0.50) + (\text{PreferredCoverage} \times 0.25) + (\text{ProficiencyBonus} \times 0.15) + (\text{ExperienceBonus} \times 0.10)$$
* **Readiness Levels:**
  * `EXCELLENT` ($\ge 85.0\%$)
  * `STRONG` ($70.0\% - 84.9\%$)
  * `ADVANCING` ($50.0\% - 69.9\%$)
  * `DEVELOPING` ($< 50.0\%$)
  * `INSUFFICIENT_DATA` (when candidate inventory or job requirements are empty)
* Returns human-readable formula strings, top strengths, and targeted actionable advice.

### 2.4 Personalized Learning & Career Development Suggestions
* **`getPersonalizedSkillRecommendations`:**
  * Recommends skills tailored to target roles or seniority gaps.
  * Filters out skills already recorded in the candidate's inventory.
  * For each recommendation, includes market demand score, prerequisites, and practical hands-on project ideas.
* **Learning Objectives Tracking:**
  * Full lifecycle support (`PLANNED`, `IN_PROGRESS`, `COMPLETED`, `ABANDONED`, `DISMISSED`).
  * Dedicated `/progress` summary endpoint providing completion rate and count breakdowns for the candidate UI.

### 2.5 Market Skill Demand & Career Trend Analytics
* **`SkillTrendServiceImpl`:**
  * Exposes top demanded skills and emerging skills.
  * Provides tenant-isolated company skill demand analytics (`CompanySkillAnalyticsResponseDto`), verifying caller belongs to the requested company.

### 2.6 Recommendation Effectiveness Measurement
* **`RecommendationAnalyticsServiceImpl`:**
  * Aggregates telemetry across reporting windows (`7d`, `30d`, `90d`, `all-time`).
  * Computes conversion funnel rates: Delivery Rate, View Rate, Save Rate, Application Conversion Rate.
  * Safeguards against division by zero.
  * Compares algorithm versions (`v1.0-baseline` vs `v2.0-engine-7dim`).
