# HUSP Module 76 — Deterministic Natural Language Assistance

### 1. Overview

Integrating with Module 62 (Deterministic Natural Language Interpretation), Module 76 provides real-time preview of recognized recruitment entities when recruiters enter conversational queries.

---

### 2. Supported Natural Language Patterns

The engine detects phrases containing natural syntax markers:
- Keywords: `with`, `in`, `years`, `yrs`, `experience`, `exp`, `looking for`, `developer`, `engineer`, `candidates`.
- Examples:
  - *"Java developers with 3 years experience in Hyderabad"*
  - *"Senior React Engineer with 5+ years exp in Bengaluru"*
  - *"Python backend developer in Remote full-time"*
  - *"Software engineers with 2 to 4 years experience in Pune"*

---

### 3. Entity Extraction Rules

1. **Search Intent**:
   - Mentions of `developer`, `engineer`, `candidates`, `lead` -> `FIND_CANDIDATES`.
   - Mentions of `jobs`, `openings`, `vacancies`, `roles` -> `FIND_JOBS`.
2. **Job Title Resolution**:
   - Matches against `CanonicalJobTitleDictionary.getAllTitles()`.
   - Resolves phrases like `java developer`, `backend developer`, `full stack`, `devops engineer`.
3. **Experience Range Parsing**:
   - `X to Y years` / `X-Y yrs` -> `minExperience: X`, `maxExperience: Y`.
   - `X+ years` / `X yrs of experience` -> `minExperience: X`, `maxExperience: null`.
4. **Location Resolution**:
   - Matches against `CanonicalLocationDictionary.getAllLocations()`.
   - Recognizes explicit remote variants (`Remote`, `Remote - India`, `Remote - US`).
5. **Skill Extraction**:
   - Scans tokens against `CanonicalSkillDictionary`.
6. **Employment Type**:
   - Resolves `Full-Time`, `Contract`, `Part-Time`.

---

### 4. Deterministic Structured Query Generation

Extracted components are automatically assembled into a clean, canonical HUSP Boolean query representation:
```text
title:"Java Developer" AND skill:"Java" AND experience>=3 AND location:"Hyderabad"
```
The UI provides an interactive **[Apply Structured Query]** action that populates this query directly into the search bar.

