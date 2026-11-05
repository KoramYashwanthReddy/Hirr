# HUSP Module 62 — Experience, Location, and Skill Interpretation

## 1. Deep Dive: Numerical Experience Interpretation

Experience requirements are one of the most common filters used in enterprise recruitment. The deterministic parser processes numerical experience expressions using explicit regular expression patterns and translates them into strongly typed `ExperienceConditionDto` records.

### 1.1 Comparison Patterns & Operator Mapping

| Natural Language Phrase | Regex Pattern Match | Mapped Operator | Min Years | Max Years |
| :--- | :--- | :--- | :--- | :--- |
| `"3 years of experience"` | `(?:with\s+)?(\d+)\s*(?:\+)?\s*(?:years?\|yrs?)(?:\s+of\s+exp(?:erience)?)?` | `EXACT` | 3 | 3 |
| `"more than 5 years of experience"` | `(?:more\s+than\|greater\s+than\|over\|>)\s*(\d+)\s*(?:years?\|yrs?)` | `GREATER_THAN` | 5 | null |
| `"at least 3 years experience"` | `(?:at\s+least\|minimum\s+of\|>=)\s*(\d+)\s*(?:years?\|yrs?)` | `GREATER_THAN_OR_EQUAL`| 3 | null |
| `"5+ years of experience"` | `(\d+)\+\s*(?:years?\|yrs?)` | `GREATER_THAN_OR_EQUAL`| 5 | null |
| `"less than 2 years experience"` | `(?:less\s+than\|under\|<)\s*(\d+)\s*(?:years?\|yrs?)` | `LESS_THAN` | null | 2 |
| `"between 3 and 7 years of experience"`| `between\s+(\d+)\s+and\s+(\d+)\s*(?:years?\|yrs?)` | `BETWEEN` | 3 | 7 |

### 1.2 OpenSearch Query Translation for Experience

When translated into OpenSearch criteria in `SearchServiceImpl` and `ValidatedSearchCriteria`:
- `EXACT` (3): `range: { "experience_years": { "gte": 3, "lte": 3 } }`
- `GREATER_THAN` (5): `range: { "experience_years": { "gt": 5 } }`
- `GREATER_THAN_OR_EQUAL` (3): `range: { "experience_years": { "gte": 3 } }`
- `LESS_THAN` (2): `range: { "experience_years": { "lt": 2 } }`
- `BETWEEN` (3..7): `range: { "experience_years": { "gte": 3, "lte": 7 } }`

---

## 2. Geographical Location Interpretation

### 2.1 Extraction Rules

Locations are extracted using word boundary checks anchored to prepositions or direct city recognition.
- Pattern: `(?:in|at|located in|based in|around)\s+([A-Za-z\s]+)`
- Resolved against `NaturalLanguageEntityDictionary.LOCATIONS`.
- Example:
  - Input: `"Find Java developers in Hyderabad"`
  - Extracted: `Location = "Hyderabad"`
  - OpenSearch translation: Term/match query on `location` and `normalized_location` fields.

---

## 3. Skill & Title Disambiguation

Certain tokens can serve as either a skill or a job title depending on context (e.g. `"Java"` vs `"Java Developer"`).

### 3.1 Disambiguation Rules

1. **Compound Title Match**:
   - If `"Java Developer"` is detected, the parser recognizes `Java Developer` as a canonical Job Title.
   - It simultaneously registers `Java` as a technical skill.
2. **Title Precedence in Intent**:
   - The presence of `"Developer"` sets the intent to `CANDIDATE_DISCOVERY` (or `JOB_DISCOVERY` if qualified by `"jobs"`).
3. **Boolean Query Construction**:
   - The skill `Java` forms the primary keyword/skill constraint in the compiled Boolean expression.

