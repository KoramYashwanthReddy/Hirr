# HUSP Module 80: Recruitment Matching vs. Search Ranking

## 1. The Distinction Mandate

In general search engines, a "relevance score" is purely textual: BM25, TF-IDF, or semantic vector distance against a search string.
In HirrApp recruitment search, recruiters are evaluating two distinct concepts simultaneously:
1. **Search Relevance Score**: How well did this entity match the keyword query and filters entered in the search bar?
2. **Recruitment Match Score**: How qualified is this candidate against specific job requirements, skills, experience depth, and eligibility criteria?

Conflating these two concepts confuses recruiters. For example:
- A candidate named "Java Developer" who has only 6 months of experience might have a **0.99 Search Relevance Score** for query `"Java"`, but only a **45% Recruitment Match Score** for a Senior Principal Engineer role.
- Conversely, a candidate with 10 years of deep distributed systems experience whose headline says "Infrastructure Architect" might have a **0.88 Search Relevance Score** for query `"Java"`, but a **94% Recruitment Match Score** against the senior job specification.

---

## 2. Architecture of Separation

Module 80 enforces complete separation in both backend DTOs and frontend presentation:

```mermaid
classDiagram
    class RankingExplanationResponse {
        +Double finalRelevanceScore
        +Double recruitmentMatchScore
        +ExplanationStatus eligibilityStatus
        +List~RankingFactorContributionDto~ factorContributions
    }
    class SearchRelevance {
        +Query Text Alignment
        +Name & Headline Matches
        +Filter Attributes
    }
    class RecruitmentMatch {
        +Required Skills (35%)
        +Preferred Skills (15%)
        +Relevant Experience (25%)
        +Education (15%)
        +Certifications (10%)
    }
    RankingExplanationResponse --> SearchRelevance : Decomposes
    RankingExplanationResponse --> RecruitmentMatch : Clarifies
```

### UI Transparency Contract:
1. The Ranking Summary displays both **Search Relevance Score** (`0.90`) and **Recruitment Match Score** (`🎯 88%`) side-by-side.
2. An explicit explanatory footnote clarifies:
   > *"Search relevance score reflects query and filter keyword alignment. Recruitment match score reflects candidate qualification against evaluated job criteria."*
3. The candidate's `eligibilityStatus` badge (`✓ Fully Eligible` vs `⚠ Below Requirement`) provides immediate qualification status without confounding search order.

