# HUSP Module 80: Ranking Position and Deterministic Tie-Breaking

## 1. Overview

In search engines, tie-breaking between candidates with identical scores is often non-deterministic or unstable between requests. This causes fluctuating search result lists and damages user trust.

HUSP enforces a strict deterministic tie-breaking hierarchy that is fully captured and explained in the decision trace.

---

## 2. Deterministic Tie-Breaking Hierarchy

When two or more candidates have equal final relevance scores, ordering is resolved sequentially:

```mermaid
flowchart TD
    A["Calculate Final Relevance Score"] --> B{"Scores Equal?"}
    B -- No --> C["Order by Final Relevance Score DESC"]
    B -- Yes --> D["Order by Search Retrieval Index ASC"]
    D --> E{"Retrieval Index Equal?"}
    E -- No --> F["Order by Retrieval Index ASC"]
    E -- Yes --> G["Order by Canonical Entity ID ASC"]
    G --> H["Deterministic Stable Order Guaranteed"]
```

1. **Primary Key: `finalRelevanceScore DESC`**:
   Higher score always ranks ahead of lower score.
2. **Secondary Key: `retrievalOrderIndex ASC`**:
   The order in which the underlying search index (OpenSearch/Elasticsearch) returned the document based on index-level shard retrieval.
3. **Tertiary Key: `entityId ASC`**:
   Canonical database primary key, ensuring absolute cross-node determinism even across re-indexing runs.

---

## 3. Decision Trace Representation

In `RankingExplanationResponse`, every stage that influenced position is mapped as a discrete `RankingDecisionTraceDto` step:

```json
[
  {
    "stepOrder": 1,
    "stepName": "Initial Candidate Retrieval",
    "explanation": "Candidate retrieved by search engine matching filter criteria with baseline score 0.85",
    "scoreAfterStep": 0.85
  },
  {
    "stepOrder": 2,
    "stepName": "Candidate Name Match Bonus",
    "explanation": "Added +0.14 for full name match to \"Sarah Jenkins\"",
    "scoreAfterStep": 0.99
  },
  {
    "stepOrder": 3,
    "stepName": "Deterministic Tie-Breaking",
    "explanation": "Ties with candidate #104 resolved deterministically by retrieval index #0 and entityId #101",
    "scoreAfterStep": 0.99
  }
]
```

This guarantees that every recruiter can see the precise chronological path of how their candidate landed at `#1`, `#2`, or `#15`.

