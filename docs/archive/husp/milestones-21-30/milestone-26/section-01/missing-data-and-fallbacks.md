# HUSP Module 26 — Missing Data and Fallbacks

**Module:** 26 of 60  
**Phase:** 4 — Query Processing and Search Experience  

---

## 1. Missing Optional Candidate Fields

Candidate profiles frequently omit optional fields (`headline`, `skills`, `location`, `experienceYears`, `currentCompany`, `avatarUrl`). `CandidateRelevanceRankingStrategy` guarantees:
- **Zero NullPointerExceptions**: Every field accessor is null-safe and blank-safe.
- **Zero Completeness Bias**: Candidates are never awarded artificial points simply for having more fields populated, nor are candidates penalized when optional fields are `null` or empty.
- **Bounded Evaluation**:
  - Strings are truncated to `MAX_FIELD_CHARS_ANALYZED = 256` characters before token comparison.
  - Skill lists are bounded to `MAX_SKILLS_EVALUATED = 30` entries.
  - Query tokens are bounded to `MAX_QUERY_TOKENS_EVALUATED = 12` terms.

---

## 2. Missing and Invalid Retrieval Scores

- If a candidate's raw retrieval score is `null`, `NaN`, `+Infinity`, `-Infinity`, or `< 0.0`:
  - `ValidatedRelevanceScore.isValidScore()` is `false`.
  - `CandidateRelevanceRankingStrategy` returns `compositeScore = null` and `matchQualityTier = MISSING_OR_UNUSABLE_MATCH` without fabricating any numeric score.
  - `SearchRelevanceRankingEngine` orders all valid-score candidates first (`effectiveRankScore DESC -> id ASC`) and places missing/invalid-score candidates afterward in deterministic `retrievalOrderIndex ASC -> id ASC` order.

