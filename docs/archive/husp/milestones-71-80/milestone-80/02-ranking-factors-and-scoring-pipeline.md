# HUSP Module 80: Ranking Factors and Scoring Pipeline

## 1. Overview

The HUSP ranking pipeline is a multi-stage scoring architecture that maps incoming queries, filter criteria, and candidate attributes into an ordered result set. Module 80 exposes every stage of this pipeline to the end user without fabricating imaginary numbers or weights.

---

## 2. Pipeline Stages and Scoring Model

### Stage 1: Retrieval Baseline Score
- **Candidate Domain**: Default base score is `0.85` for all candidates retrieved via OpenSearch query filters or database LIKE matching.
- **Job Domain**: Default base score is `0.85`.

### Stage 2: Direct Text & Lexical Alignment
- **Name Match Bonus**:
  - Full or partial candidate name match to query: `+0.14`.
  - Direction: `POSITIVE`.
  - Evidence: Exact string match with candidate full name.
- **Headline / Title Role Match**:
  - Professional title matches query keyword: `+0.10`.
  - Direction: `POSITIVE`.
  - Evidence: Candidate headline contains query term.
- **Job Lexical Scoring**:
  - Exact Title Match: `+100` raw points (`+0.20` normalized).
  - Title Prefix Match: `+50` raw points (`+0.10` normalized).
  - Title Substring Match: `+25` raw points (`+0.05` normalized).
  - Company Name Match: `+15` raw points (`+0.03` normalized).
  - Job Skills Match: `+10` raw points (`+0.02` normalized).

### Stage 3: Criteria & Skills Alignment
- **Required Skills Match**:
  - Evaluated against mandatory job requirements or explicit query skill filters.
  - Direction: `POSITIVE` (`+0.05` per skill or proportional to matching weight 35%).
- **Preferred Skills Match**:
  - Evaluated against preferred qualifications (Module 66).
  - Direction: `POSITIVE` (proportional to weight 15%).
- **Missing Criteria**:
  - Missing required skills or negative filters are explicitly isolated under `missingCriteria`.

### Stage 4: Personalization Re-Ranking (Module 71)
- **Non-Exclusionary Boosts**:
  - Location Preference Alignment: Up to `+5.0` boost points.
  - Employment Type Alignment: Up to `+3.0` boost points.
  - Role / Skill Affinity Alignment: Up to `+8.0` boost points.
  - Hard Ceiling: Max cumulative personalization boost is capped at `+20.0` points.
- **Transparency Invariant**:
  - If applied, `personalizationInfluenced` is flagged as `true`, and the specific contributing preference is logged in `personalizationFactors`.

### Stage 5: Deterministic Tie-Breaking
When two candidates share identical relevance scores, the system applies deterministic tie-breaking:
1. `score DESC` (highest score wins)
2. `retrievalOrderIndex ASC` (earliest retrieved record wins)
3. `entityId ASC` (canonical database primary key order)

No random or arbitrary order is ever introduced.

