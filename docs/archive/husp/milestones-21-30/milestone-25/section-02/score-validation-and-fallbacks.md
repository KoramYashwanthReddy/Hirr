# HUSP Module 25 — Score Validation and Fallbacks

**Module:** 25 of 60  
**Phase:** 4 — Query Processing and Search Experience  

---

## 1. Score Validation Classification (`ValidatedRelevanceScore`)

Every candidate's raw `Double` score is evaluated via `ValidatedRelevanceScore.evaluate(rawScore, maxBoundedScore)`:

| Raw Score Condition | `ScoreValidityState` | `validScore` | `sanitizedScore` | Behavior |
|---|---|---|---|---|
| `rawScore == null` | `MISSING` | `false` | `null` | Placed after valid-score candidates in `retrievalOrderIndex ASC` order; never fabricated |
| `Double.isNaN(rawScore)` or `Double.isInfinite(rawScore)` | `INVALID_NON_FINITE` | `false` | `null` | Sanitized to `null`; placed after valid-score candidates |
| `rawScore < 0.0d` | `INVALID_NEGATIVE` | `false` | `null` | Sanitized to `null`; placed after valid-score candidates |
| `rawScore > maxBoundedScore` | `CLAMPED` | `true` | `maxBoundedScore` | Clamped to configured ceiling (`10,000.0`) |
| `0.0d <= rawScore <= maxBoundedScore` | `VALID` | `true` | `rawScore` | Preserved exact |

---

## 2. Non-Fabrication Guarantee

When a retrieval score is missing (`null`) or invalid (`NaN`, `Infinity`, `< 0.0`), `SearchRelevanceRankingEngine` **never** fabricates a fake numeric relevance score (such as `0.0` or `1.0`). The DTO's `score` field is set to `null`, and the candidate is ordered deterministically after all candidates that possess valid finite non-negative scores.

