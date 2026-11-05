# Module 21 — Synonym Dictionary and Governance

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 21 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-01  

---

## 1. Synonym Rule Model (`SynonymRule`)

Every synonym entry in HUSP is governed by a strongly typed `SynonymRule`:
- `ruleId`: Unique identifier matching `^[A-Z0-9_-]{3,40}$` (e.g., `SYN-JOB-001`).
- `canonicalTerm`: Normalized canonical term or phrase.
- `alternatives`: Non-empty list (max 8 per rule) of normalized alternative terms/phrases.
- `direction`: `BIDIRECTIONAL` or `DIRECTIONAL` (`SynonymDirection`).
- `applicableEntityTypes`: Set of `SearchEntityType` (`JOB`, `CANDIDATE`, `COMPANY`, `DOCUMENT`), or empty set for global applicability.
- `locale`: Validated ISO locale (`en`).
- `enabled`: Boolean toggle allowing administrative deactivation without deleting the rule.
- `version`: Positive integer version for change tracking.

---

## 2. Governed Default Rules

| Rule ID | Canonical Term | Alternatives | Direction | Entity Scope |
| :--- | :--- | :--- | :--- | :--- |
| `SYN-JOB-001` | `software engineer` | `software developer` | `BIDIRECTIONAL` | `JOB`, `CANDIDATE` |
| `SYN-REC-002` | `recruiter` | `talent acquisition` | `BIDIRECTIONAL` | `JOB`, `CANDIDATE`, `COMPANY` |
| `SYN-DOC-003` | `resume` | `cv`, `curriculum vitae` | `BIDIRECTIONAL` | `DOCUMENT`, `CANDIDATE` |
| `SYN-TECH-004` | `full-stack` | `full stack`, `fullstack` | `BIDIRECTIONAL` | All (`GLOBAL`) |
| `SYN-TECH-005` | `backend` | `back-end`, `back end` | `BIDIRECTIONAL` | All (`GLOBAL`) |
| `SYN-TECH-006` | `frontend` | `front-end`, `front end` | `BIDIRECTIONAL` | All (`GLOBAL`) |
| `SYN-TECH-007` | `k8s` | `kubernetes` | `DIRECTIONAL` | `JOB`, `CANDIDATE` |
| `SYN-TECH-008` | `postgres` | `postgresql` | `BIDIRECTIONAL` | `JOB`, `CANDIDATE` |

---

## 3. Atomic Validation & Rejection Safeguards

`GovernedSynonymDictionary.loadRules(...)` validates the entire candidate rule collection before swapping the active dictionary reference:
1. **Null / Blank Rejection:** Any null rule, blank `canonicalTerm`, or blank alternative is rejected with `IllegalArgumentException`.
2. **Duplicate ID Rejection:** Duplicate `ruleId` values within a rule set are rejected.
3. **Normalization Consistency:** Every canonical and alternative term is normalized via `SearchQueryNormalizer.normalize(...)`.
4. **Self-Referential Rejection:** If a normalized alternative equals the normalized `canonicalTerm`, the configuration is rejected.
5. **DSL Marker Prohibition:** Terms containing `{`, `}`, `_index`, `_script`, `_source`, `_routing`, `match_all`, `query_string`, or `function_score` are rejected.

