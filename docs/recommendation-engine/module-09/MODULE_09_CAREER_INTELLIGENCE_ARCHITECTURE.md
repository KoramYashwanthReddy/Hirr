# Module 09: User Profile, Skills & Career Intelligence Architecture

## 1. Executive Summary

Module 09 builds the **Career Intelligence Layer** for the HirrApp Recommendation Engine. It extracts, validates, normalizes, and aggregates rich professional signals from canonical profile models without duplicating user records, schemas, or storage tiers.

The Career Intelligence Layer serves downstream recommendation modules (Module 10: Candidate Search, Module 11: Job Recommendations, Module 13: Company Matching, Module 14: People You May Know, Module 15: Skill Gap & Learning) by answering:
* Which canonical skills does a user possess and at what proficiency?
* Which skills are backed by tangible evidence (work experience, projects, certifications) versus self-declared?
* What is the user's verified total experience duration and derived career tier?
* What are the user's explicit job preferences and active career goals?
* What is the user's inferred primary behavioral intent (via Module 08)?

---

## 2. Canonical Data Model Reuse

Strictly adhering to architectural guidelines, Module 09 establishes a canonical source of truth by reusing existing entities and repositories:

| Signal Dimension | Canonical Entity | Canonical Repository | Module 09 Role |
|---|---|---|---|
| Basic Profile & Headline | `UserProfile` | `UserProfileRepository` | Headline, current title, industry, location, summary |
| Work History & Tenure | `UserExperience` | `UserExperienceRepository` | Experience duration calculation, skill evidence extraction |
| Skill Associations | `UserSkill` & `Skill` | `UserSkillRepository`, `SkillRepository` | Skill catalog, proficiency level, verification status, experience years |
| Academic Background | `UserEducation` | `UserEducationRepository` | Highest degree completed, field of study |
| Certifications | `UserCertification` | `UserCertificationRepository` | Active credential count and validation |
| Career Goals | `UserCareerGoal` | `UserCareerGoalRepository` | Active career targets |
| Explicit Job Preferences | `UserJobPreference` | `UserJobPreferenceRepository` | Desired titles, work modes, target locations, salary |
| Behavioral Intent | `UserInterestProfile` | `RecommendationInterestSignalProvider` | Inferred search intent and category/skill affinities |

---

## 3. Experience Duration & Career Level Mapping

Total professional experience is calculated deterministically by evaluating non-negative duration across all recorded `UserExperience` entities:

$$\text{Tenure} = \sum_{e \in \text{Experiences}} \max\left(0.5, \text{EndYear}(e) - \text{StartYear}(e)\right)$$

Where active roles ($\text{currentlyWorking} = \text{true}$) use the current calendar year.

The calculated tenure maps to standardized career tiers:

| Experience Duration | Derived CareerLevel | Scope & Seniority |
|---|---|---|
| $0.0 - 2.9$ Years | `ENTRY_LEVEL` | Graduate, junior developer, associate |
| $3.0 - 5.9$ Years | `MID_LEVEL` | Mid-level engineer, specialist |
| $6.0 - 9.9$ Years | `SENIOR` | Senior engineer, team tech lead |
| $10.0 - 14.9$ Years | `LEAD_PRINCIPAL` | Staff engineer, principal architect, engineering manager |
| $15.0+$ Years | `EXECUTIVE` | Director, VP of Engineering, CTO |

---

## 4. Skill Verification & Evidence Hierarchy

To maintain platform trust without premature external verification integrations, Module 09 classifies user skills into three deterministic tiers:

1. **`DECLARED`**: Self-reported skill on user profile without linked project or work history evidence.
2. **`EVIDENCE_SUPPORTED`**: The skill identifier or alias is detected in associated `UserExperience.skills` or `UserExperience.description` text.
3. **`VERIFIED`**: Explicitly validated via formal assessment or verified credential workflow.

---

## 5. Caching and Invalidation Lifecycle

Career intelligence profiles are cached in Redis to minimize database lookups during recommendation scoring:

* **Key Format**: `hirr:rec:career-intel:user:{userId}`
* **TTL**: 3600 seconds (1 hour)
* **Automatic Invalidation**: Triggered whenever a skill is added, updated, or removed, or when profile recomputation is invoked.
* **Fault Tolerance**: Resilient `ObjectProvider<CacheService>` fallback to PostgreSQL if Redis is disabled or offline.
