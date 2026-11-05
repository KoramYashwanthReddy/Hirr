# HirrApp Unified Search Platform (HUSP) — Module 64
## Contextual Query Preview and Differential Explanation

### 1. Purpose of Dual Preview
The contextual query preview provides immediate transparency into how a follow-up instruction alters the active search state. Users can inspect the exact mutations before or during search execution.

### 2. Differential Preview Model (`ContextualPreviewDto`)

```json
{
  "sessionId": "sess-a91b4f2c",
  "contextVersion": 2,
  "domain": "CANDIDATE",
  "detectedOperation": "ADD",
  "refinement": true,
  "requiresClarification": false,
  "retainedConditions": [
    "Skill: Java",
    "Location: Hyderabad"
  ],
  "addedConditions": [
    "Skill: Spring Boot",
    "Experience: At least 3 years"
  ],
  "removedConditions": [],
  "modifiedConditions": [],
  "compiledBooleanQuery": "(skills:\"Java\" AND skills:\"Spring Boot\") AND location:\"Hyderabad\" AND experience:>=3",
  "humanReadableSummary": "Refined Search [ADD] (CANDIDATE): Skills: Java, Spring Boot | Location: Hyderabad | Experience: At least 3 years"
}
```

### 3. Differential Breakdown Categories
1. **Retained Conditions**:
   - Criteria preserved from earlier search turns without modification.
2. **Added Conditions**:
   - New skills, locations, or exclusions introduced by the follow-up phrase.
3. **Removed Conditions**:
   - Explicitly dropped skills, locations, or cleared filters.
4. **Modified Conditions**:
   - Replaced criteria (e.g., `Location: Hyderabad -> Bengaluru` or `Skill: Python -> Kotlin`).
5. **Clarification Alerts**:
   - If ambiguity or contradiction is detected, `requiresClarification = true` and `clarificationPrompt` outlines what needs resolution.

