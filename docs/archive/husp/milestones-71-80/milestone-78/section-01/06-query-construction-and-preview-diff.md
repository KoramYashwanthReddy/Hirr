# HUSP Module 78 — Alternative Query Construction and Preview Diff

## Non-Mutating Query Definitions, Safety Verification, and Condition Diffs

### 1. Non-Mutating Alternative Construction

A core engineering principle of Module 78 is **zero unintended mutation**:
- The user's original query, search parameters, and session history remain pristine.
- An alternative query is constructed as an independent `RecoveryRecommendationDto` with:
  - `originalCondition`: Exact sub-expression or filter value before relaxation.
  - `proposedCondition`: Proposed replacement condition.
  - `proposedQuery`: Fully formed executable query string.
  - `proposedFilters`: Updated filter map reflecting relaxed parameters.

---

### 2. Query Condition Diff Engine (`generatePreview`)

Before a user confirms an alternative search, the system computes an itemized diff via `POST /api/v1/search/zero-result-recovery/preview`:

```json
{
  "originalQuery": "Java AND Spring Boot AND Docker",
  "proposedQuery": "Java AND (Spring Boot OR Docker)",
  "diffs": [
    {
      "conditionKey": "query_text",
      "changeType": "MODIFIED",
      "originalValue": "Java AND Spring Boot AND Docker",
      "proposedValue": "Java AND (Spring Boot OR Docker)",
      "explanation": "Query expression transformed to broaden or correct search constraints."
    },
    {
      "conditionKey": "location",
      "changeType": "MODIFIED",
      "originalValue": "San Jose",
      "proposedValue": "San Francisco Bay Area, California",
      "explanation": "Filter value broadened or updated."
    }
  ],
  "changedConditionsCount": 2,
  "unchangedConditionsCount": 4,
  "safeToExecute": true
}
```

Diff change types:
- `MODIFIED`: Existing query text or filter altered to a broader/corrected value.
- `ADDED`: New fallback criterion introduced (e.g. Remote option).
- `REMOVED`: Highly restrictive secondary constraint removed.
- `UNCHANGED`: Tenant boundaries, mandatory role filters, and core keywords confirmed untouched.

