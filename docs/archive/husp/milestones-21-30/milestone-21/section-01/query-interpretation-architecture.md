# Module 21 — Query Interpretation Architecture

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 21 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-01  

---

## 1. Architectural Purpose

Module 21 introduces the **Controlled Query Interpretation Layer** (`com.hyrrapp.search.interpretation`) between Module 19 (`SearchQueryNormalizer`) and Module 20 (`OpenSearchMultiFieldQueryBuilder` / `DefaultUnifiedSearchExecutionAdapter`).

Its core architectural mandate is to improve recall for recruitment-domain synonyms (`software engineer` <-> `software developer`, `resume` <-> `cv`, `k8s` -> `kubernetes`) and common typographical errors (`kubernets` -> `kubernetes`, `opensaerch` -> `opensearch`) **without**:
1. Overwriting or discarding the caller's original normalized query intent.
2. Performing uncontrolled recursive synonym expansion.
3. Rewriting short/ambiguous tokens (`c`, `go`, `java`, `sql`, `hr`, `ui`, `qa`) or punctuation-sensitive technical skills (`c++`, `c#`, `.net`).
4. Bypassing authentication, role authorization, visibility, or server-side tenant isolation (`companyId`).

---

## 2. Pipeline Position & Data Flow

```mermaid
flowchart LR
    A["UnifiedSearchRequestValidator (Module 18)"] --> B["SearchQueryNormalizer (Module 19)"]
    B --> C["NormalizedSearchQuery (Original Intent Preserved)"]
    C --> D["DefaultSearchQueryInterpreter (Module 21)"]
    D --> E["GovernedSynonymDictionary (Single-Pass)"]
    D --> F["TypoRecoveryEngine (Conservative Edit Distance)"]
    E --> G["InterpretedSearchQuery"]
    F --> G
    G --> H["OpenSearchMultiFieldQueryBuilder (Module 20/21)"]
    H --> I["OpenSearch BoolQuery (1.0x Original + 0.75x Synonyms + 0.60x Typos + Tenant/Visibility Filters)"]
```

---

## 3. Core Components

| Component | Package | Responsibility |
| :--- | :--- | :--- |
| `SearchQueryInterpreter` | `com.hyrrapp.search.interpretation` | Contract accepting a validated `NormalizedSearchQuery` and target `Collection<SearchEntityType>` to produce an immutable `InterpretedSearchQuery`. |
| `DefaultSearchQueryInterpreter` | `com.hyrrapp.search.interpretation` | Coordinates single-pass synonym expansion and conservative typo recovery according to `SearchQueryInterpretationProperties`. |
| `InterpretedSearchQuery` | `com.hyrrapp.search.interpretation` | Immutable value object preserving `originalNormalizedQuery`, bounded `synonymAlternatives`, bounded `typoRecoveryCandidates`, `appliedSynonymRuleIds`, `fuzzyEligibleTokens`, and `QueryInterpretationOutcome`. |
| `GovernedSynonymDictionary` | `com.hyrrapp.search.interpretation` | Validates and stores versioned `SynonymRule` definitions, normalizes all rule terms via `SearchQueryNormalizer`, and executes single-pass whole-term expansion. |
| `TypoRecoveryEngine` | `com.hyrrapp.search.interpretation` | Applies Damerau-Levenshtein (optimal string alignment) against a curated recruitment/engineering vocabulary while protecting short and technical tokens. |
| `SearchQueryInterpretationProperties` | `com.hyrrapp.search.interpretation` | Externalized configuration (`hyrrapp.search.interpretation.*`) governing feature flags and resource bounds. |

