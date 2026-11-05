# HUSP Module 62 — Interpretation Transparency

## 1. Transparency as an Enterprise Imperative

In recruitment software, "black box" query modification causes user distrust. When a recruiter types a complex sentence, they must know:
1. Did the system understand what I meant?
2. Which filters were applied automatically?
3. Which criteria were excluded?
4. How can I undo or modify the system's interpretation if it differs from my intent?

---

## 2. Transparency Mechanisms in HUSP

### 2.1 The Interpretation Banner

Whenever a search request returns a non-null `interpretation` with confidence state other than `UNINTERPRETED`, the frontend renders a prominent **Smart Interpretation Banner** directly above the search feed:

```
+---------------------------------------------------------------------------------------------+
| [SMART INTERPRETATION]  DETERMINISTIC MATCH                                             [X] |
| Showing candidates with skill Java, title Java Developer, experience > 5 yrs, in Hyderabad   |
| [Skill: Java] [Title: Java Developer] [Exp: > 5 yrs] [Location: Hyderabad]                 |
+---------------------------------------------------------------------------------------------+
```

### 2.2 Interactive Filter Badges & Chips

Each extracted entity is rendered as a distinct pill badge:
- `Skill: Java`
- `Title: Java Developer`
- `Location: Hyderabad`
- `Experience: > 5 yrs`
- `Excluded: Android`

Clicking any pill or the `[X]` dismiss button:
- Immediately reverts the search to the literal raw query string.
- Hides the interpretation banner for the remainder of the session or until a new query is submitted.
- Ensures the user maintains 100% final control over search execution.

### 2.3 Diagnostic Rule Auditing

In the JSON response payload, every interpretation includes `matchedRules`:
```json
"matchedRules": [
  "INTENT_RULE: CANDIDATE_DISCOVERY",
  "TITLE_RULE: Java Developer",
  "SKILL_RULE: Java",
  "EXPERIENCE_RULE: > 5 yrs",
  "LOCATION_RULE: Hyderabad"
]
```
This enables frontend developers, QA engineers, and system auditors to inspect the exact rule chain that produced the interpretation without needing access to backend server logs.

