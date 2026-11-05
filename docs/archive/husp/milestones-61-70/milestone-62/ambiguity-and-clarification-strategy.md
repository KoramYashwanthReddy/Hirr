# HUSP Module 62 — Ambiguity and Clarification Strategy

## 1. The Challenge of Ambiguity in Deterministic Systems

Because HUSP strictly forbids probabilistic AI or LLMs, handling conversational ambiguity cannot rely on "best-guess" hallucinations. In enterprise recruitment and security contexts, guessing wrong could exclude qualified candidates, violate hiring policies, or expose confidential requisitions.

Therefore, HUSP implements a transparent, deterministic **Ambiguity and Clarification Strategy**.

---

## 2. Ambiguity Scenarios & Deterministic Handling

### 2.1 Scenario 1: Competing Domain Markers

- **Input**: `"Java developers hiring in Hyderabad"`
- **Ambiguity**: Does the user want developers who are currently hiring (Candidate / Recruiter), or companies hiring developers?
- **Deterministic Resolution**:
  - The verb `"hiring"` indicates an employer action, but `"developers"` is the subject.
  - The engine assigns `SearchIntentType.UNIVERSAL_DISCOVERY`.
  - Sets confidence state to `PARTIAL_INTERPRETATION`.
  - Records diagnostic rule: `AMBIGUITY: Multiple potential intents detected (CANDIDATE vs JOB/COMPANY). Defaulted to UNIVERSAL_DISCOVERY.`
  - Search executes across both Candidate and Job domains, presenting federated results.

### 2.2 Scenario 2: Unmatched Qualifying Adjectives

- **Input**: `"Find rockstar ninja Java developers"`
- **Ambiguity**: `"rockstar"` and `"ninja"` are non-standard subjective buzzwords not present in `NaturalLanguageEntityDictionary`.
- **Deterministic Resolution**:
  - Non-dictionary adjectives are safely pruned from the structured filters.
  - The core canonical entities (`Java Developer`, `Java`) are extracted.
  - Confidence state is set to `RULE_MATCH` or `PARTIAL_INTERPRETATION`.
  - User summary clarifies: `"Showing candidates with skill Java and title Java Developer"`.

### 2.3 Scenario 3: Contradictory Experience Bounds

- **Input**: `"Java developers with less than 2 years and more than 5 years of experience"`
- **Ambiguity**: Logically disjoint ranges.
- **Deterministic Resolution**:
  - Detected as a contradiction during experience normalization.
  - Sets confidence state to `CLARIFICATION_REQUIRED`.
  - Does not construct an impossible range query (`gt: 5 AND lt: 2`).
  - Falls back to treating the experience terms as descriptive keywords while querying for `Java Developer`.
  - Adds user guidance tip in the interpretation banner.

---

## 3. Confidence State Progression

```
+-------------------------------------------------------------------------------+
| EXACT_MATCH            | All tokens accounted for by dictionary & rules.       |
| RULE_MATCH             | Strong template match; minor stop words skipped.     |
| PARTIAL_INTERPRETATION | Key entities found; unknown nouns retained as text.   |
| CLARIFICATION_REQUIRED | Ambiguous or conflicting constraints detected.       |
| UNINTERPRETED          | No natural language patterns matched (raw search).   |
+-------------------------------------------------------------------------------+
```

