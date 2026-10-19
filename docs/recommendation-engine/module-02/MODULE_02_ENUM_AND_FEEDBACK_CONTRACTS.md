# HIRRAPP — RECOMMENDATION ENGINE
## MODULE 02: RECOMMENDATION DOMAIN MODELS, DTOs & SHARED CONTRACTS
### DOCUMENT 02: ENUM & FEEDBACK CONTRACTS SPECIFICATION

---

## 1. Overview

This document specifies the core enumerated types and feedback contracts underpinning the HirrApp Recommendation Engine. All enums support case-insensitive JSON deserialization via `@JsonCreator`, stable serialized string representations via `@JsonValue`, and full validation rejection of unsupported values.

---

## 2. Recommendation Category Contract (`RecommendationCategory`)

### A. Enum Values & Future Module Ownership

| Category | Serialized String | Owning Roadmap Module | Functional Description |
| :--- | :--- | :--- | :--- |
| `JOBS` | `"JOBS"` | Module 08 & 14 | Personalized job postings matched to user preferences and skills |
| `SIMILAR_JOBS` | `"SIMILAR_JOBS"` | Module 09 | Related jobs displayed on job detail pages |
| `COMPANIES` | `"COMPANIES"` | Module 10 | Company discovery based on industry, hiring activity, and network |
| `PEOPLE` | `"PEOPLE"` | Module 11 | Professional networking and connection suggestions |
| `CANDIDATES` | `"CANDIDATES"` | Module 12 & 15 | Talent pool candidate ranking for recruiters and hiring managers |
| `SKILLS` | `"SKILLS"` | Module 13 | Skills gap analysis and upskilling suggestions |
| `CAREER_GROWTH` | `"CAREER_GROWTH"` | Module 16 | Career pathway and role progression recommendations |
| `HIRING_ACTIONS` | `"HIRING_ACTIONS"` | Module 17 | Actionable pipeline nudges for recruiters |
| `INTERVIEW_PREPARATION` | `"INTERVIEW_PREPARATION"` | Module 18 | Targeted prep questions, topics, and tips for scheduled interviews |

### B. Serialization & Deserialization Behavior
- **Case-Insensitivity:** Implemented via `fromValue(String value)`. Accepts `"jobs"`, `"Jobs"`, `"JOBS"`.
- **Validation Failure:** Unknown or unsupported values throw `IllegalArgumentException` caught by global exception handlers resulting in `400 Bad Request`.
- **Ordinal Independence:** Serialized representations rely strictly on `.name()` and not Java ordinal integers.

---

## 3. Recommendation Feedback Contract (`FeedbackType` & Request)

### A. Feedback Taxonomy

| Feedback Type | Semantic Intent | Action Effect on Engine |
| :--- | :--- | :--- |
| `RELEVANT` | Positive implicit/explicit feedback | Increases feature weights for matching traits (skills, industry) |
| `NOT_RELEVANT` | Negative explicit feedback | Suppresses similar items and penalizes matched traits |
| `NOT_INTERESTED` | Negative general preference | Deprecates interest category without hard blocking company/poster |
| `DISMISS` | Soft dismiss / hide | Hides specific item from current active feed; no hard trait penalty |
| `SAVE` | Positive explicit bookmark | Tracks item interest; does not imply application completion |
| `APPLIED` | Strong positive milestone | Marks recommendation converted; adjusts funnel stage |
| `ALREADY_KNOWN` | Informational network status | Avoids re-recommending without negative scoring impact |
| `INAPPROPRIATE` | Safety / Moderation flag | Suppresses item immediately and queues for trust & safety review |

### B. Feedback Submission Contract (`RecommendationFeedbackRequest`)

Submitted by authenticated clients to record feedback:

```json
{
  "recommendationId": "b48c66e7-df90-4e0e-a6a9-839f99bc7b99",
  "category": "JOBS",
  "targetId": 101,
  "feedbackType": "NOT_RELEVANT",
  "reason": "Salary lower than current target",
  "trackingId": "trk-7729-ab"
}
```

Validation constraints:
- `recommendationId`: Required (`@NotBlank`).
- `category`: Required (`@NotNull`).
- `targetId`: Required (`@NotNull`, `@Positive`).
- `feedbackType`: Required (`@NotNull`).
- `reason`: Optional (`@Size(max = 500)`).
- **User Derivation:** User identity is strictly resolved from `SecurityContextHolder`; clients cannot submit feedback on behalf of other users.

---

## 4. Match & Explanation Taxonomy (`ExplanationType`)

Used by the ranking and explainability layer to provide transparent reasons:

| Explanation Type | Definition |
| :--- | :--- |
| `SKILL_MATCH` | Recommended item shares high-weight verified skills with user profile |
| `LOCATION_MATCH` | Matches user's preferred work location or remote preference |
| `JOB_PREFERENCE_MATCH` | Aligns with role title, employment type, or minimum compensation preferences |
| `EXPERIENCE_MATCH` | Candidate years and seniority match requisition criteria |
| `INDUSTRY_MATCH` | Matches target sector or domain expertise |
| `CAREER_GOAL_MATCH` | Supports declared forward-looking career trajectory |
| `PROFESSIONAL_INTEREST` | Based on engaged content, followed topics, or industry discussions |
| `RELATED_JOB` | Derived from currently viewed job posting's traits |
| `POPULARITY` | High engagement velocity in community |
| `RECENCY` | Recently posted high-affinity opportunity |

---

## 5. Sorting Taxonomy (`RecommendationSortField`)

Permitted sort parameters for recommendation query endpoints:
1. `RELEVANCE`: Default hybrid sorting factoring score, freshness, and diversity.
2. `MATCH_SCORE`: Strict descending score rank.
3. `RECENT`: Chronological order of recommendation generation or posting date.
