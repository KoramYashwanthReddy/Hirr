# HUSP Module 26 — Candidate Ranking Signal Registry

**Module:** 26 of 60  
**Phase:** 4 — Query Processing and Search Experience  

---

## 1. Approved Candidate Ranking Signals (`CandidateRankingSignal`)

| Signal | Source Field / Metadata | Purpose & Relevance Justification | Mandatory for Numeric Score? | Missing Value Handling | Max Contribution |
|---|---|---|---|---|---|
| `RETRIEVAL_BASE_SCORE` | `CandidateSearchResultDto.score` (`ValidatedRelevanceScore`) | Captures multi-field OpenSearch BM25 or local projection lexical match quality | **Yes** | If `null`/invalid, no numeric score is fabricated (`compositeScore = null`) | `10,000.0` |
| `EXACT_SKILL_MATCH` | `CandidateSearchResultDto.skills` (`attributes.skills`) | Rewards explicit alignment between normalized query tokens/synonyms and candidate skills | No | `0.0` boost (never penalized) | `+4.50` (`+1.50` per primary skill, `+0.75` per synonym skill) |
| `HEADLINE_ROLE_MATCH` | `CandidateSearchResultDto.headline` (`attributes.headline`) | Rewards alignment between the user's query and the candidate's professional role/headline | No | `0.0` boost (never penalized) | `+2.00` (`+2.00` full phrase, or `+0.75` per token up to `+1.50`) |
| `LOCATION_QUERY_ALIGNMENT` | `CandidateSearchResultDto.location` (`attributes.location`) | Rewards query token alignment with the candidate's geographic location | No | `0.0` boost (never penalized) | `+0.50` |

---

## 2. Prohibited Signals (`CandidateRankingSignal.PROHIBITED_RANKING_ATTRIBUTES`)

To prevent bias, privacy leakage, and proxy discrimination, the following fields and concepts are **strictly prohibited** from contributing to `CandidateRelevanceRankingStrategy`:
- **Identity & Photograph Proxies**: `fullName`, `avatarUrl`, `userId`
- **Employer Pedigree Proxy**: `currentCompany`
- **Seniority / Age Proxy**: Unconditional `experienceYears` boosting (experience years are used only when the user explicitly filters by `experienceYears` or sorts by `experience_desc` / `experience_asc`)
- **Protected & Sensitive Characteristics**: `gender`, `age`, `dateOfBirth`, `religion`, `ethnicity`, `race`, `disability`, `maritalStatus`, `nationality`, `salaryExpectation`

