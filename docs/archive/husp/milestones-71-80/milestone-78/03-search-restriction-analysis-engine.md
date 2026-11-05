# HUSP Module 78 — Search Restriction Analysis Engine

## Root Cause Evaluation for Over-Constrained Searches

### 1. Analysis Domains

`DeterministicRecoveryAnalysisEngine` evaluates candidate search queries across 7 distinct analytical dimensions:

```mermaid
graph TD
    Query[Unsuccessful Search Query & Active Filters] --> Classify[Classification Engine]
    Classify --> D1[1. Syntax & Delimiters]
    Classify --> D2[2. Boolean Conjunction Density]
    Classify --> D3[3. Geographic / Location Breadth]
    Classify --> D4[4. Experience Numeric Ranges]
    Classify --> D5[5. Skill Conjunctions & Complementarity]
    Classify --> D6[6. Canonical Job Title Variations]
    Classify --> D7[7. Natural Language Conversational Markers]
```

---

### 2. Analytical Rules & Heuristics

1. **Syntax Errors**:
   - Evaluates unmatched double quotes: `^([^"]*"[^"]*")*[^"]*"[^"]*$`
   - Counts opening `(` and closing `)` parentheses.
   - Triggers `rec_syntax_quote` recommendation with Priority 1.
2. **Boolean AND Conjunction Density**:
   - Counts `AND` occurrences in query text.
   - If count $\ge 3$, queries require 4+ criteria simultaneously. Recommends grouping into `OR` clauses (`rec_bool_relax`).
3. **Geographic Granularity**:
   - Matches city names against `CanonicalLocationDictionary`.
   - If a specific non-remote city is used without state/country or remote allowance, flags location as a bottleneck.
4. **Experience Numerical Constraints**:
   - Detects inverted ranges ($min > max$, e.g. `8-4` years).
   - Detects narrow ranges ($max - min \le 1$, e.g. `5-6` years).
5. **Skill Conjunction vs Disjunction**:
   - Analyzes skills filter list or extracted query terms.
   - If $\ge 3$ skills are conjoined, proposes core skill + any secondary skill pattern: `CoreSkill AND (Skill2 OR Skill3)`.
6. **Title Nomenclature Discrepancies**:
   - Checks against `CanonicalJobTitleDictionary`.
   - Identifies whether the search uses an uncommon title variant or if approved canonical variations exist.
7. **Conversational Stop Word Burden**:
   - Assesses conversational recruitment queries (e.g. *"looking for senior Java developers with 5 years exp in Hyderabad"*).
   - Evaluates conversion to targeted structured field parameters.

