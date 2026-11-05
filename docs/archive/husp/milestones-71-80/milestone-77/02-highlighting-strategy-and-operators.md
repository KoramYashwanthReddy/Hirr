# HUSP Module 77 — Highlighting Strategy and Operators

## Multi-Type Matching and Term Extraction Strategy

### 1. Match Type Classification

The highlighting engine classifies matches into distinct semantic types defined in `HighlightMatchType`:

| Match Type | Operator / Format | Description & Example | CSS Token |
| :--- | :--- | :--- | :--- |
| `KEYWORD` | Bare token (`Java`) | Unquoted single term matched against text with word boundary enforcement. | `srch-hl-keyword` |
| `EXACT_PHRASE` | Double quotes (`"Senior Engineer"`) | Exact contiguous phrase match, preserving case-insensitive sequence and whitespace. | `srch-hl-exact_phrase` |
| `SKILL` | Canonical skill dictionary | Skill identified in query mapped to canonical taxonomy (`k8s` -> `Kubernetes`). | `srch-hl-skill` |
| `JOB_TITLE` | Canonical title dictionary | Job title with seniority hierarchy preserved (`Staff Software Engineer`). | `srch-hl-job_title` |
| `LOCATION` | Canonical location dictionary | Geospatial match (`Bengaluru`, `Remote`) mapped to canonical hierarchies. | `srch-hl-location` |
| `BOOLEAN_POSITIVE` | Boolean AND / OR operand | Non-negated term participating in an evaluated Boolean expression. | `srch-hl-boolean_positive` |

---

### 2. Term Extraction Pipeline (`DeterministicQueryTermExtractor`)

The extractor processes the raw search expression in deterministic stages:

```
Raw Query
   │
   ▼
[ 1. Extract Exact Phrases: "([^\"]+)" ] ───> Recorded as EXACT_PHRASE
   │ (remove phrases from query string)
   ▼
[ 2. Extract Field-Scoped Queries: field:"val" ] ───> Map field constraints
   │
   ▼
[ 3. Detect and Extract NOT Exclusions: NOT term, -term ] ───> Recorded in ExcludedTerms
   │ (remove NOT clauses completely)
   ▼
[ 4. Strip Boolean Conjunctions & Stopwords ] ───> (AND, OR, NOT, the, with...)
   │
   ▼
[ 5. Match Residual Tokens against Dictionaries ] ───> Skills, Titles, Locations, Keywords
```

---

### 3. Overlap Resolution and Span Priority

When both an exact phrase (e.g., `"Senior Software Engineer"`) and individual keywords (e.g., `"Software"`) match the same span of text, the highlighting algorithm resolves overlaps deterministically:
1. **Span Priority**: `EXACT_PHRASE > SKILL > JOB_TITLE > LOCATION > KEYWORD`.
2. **Longer Match Supersedes Shorter Match**: An exact phrase encompassing multiple words takes precedence over sub-word or single-word keyword matches within that span.
3. **Deduplication**: Match spans are sorted by start index ascending and length descending; any overlapping subsequent span is trimmed or skipped.

