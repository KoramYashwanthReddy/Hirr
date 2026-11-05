# HirrApp Unified Search Platform (HUSP) — Module 64
## Structured Context Data Model Specification

### 1. Model Structure (`SearchContextStateDto`)

```json
{
  "sessionId": "sess-a91b4f2c",
  "contextVersion": 3,
  "domain": "CANDIDATE",
  "skills": [
    "Java",
    "Spring Boot"
  ],
  "jobTitles": [
    "Backend Developer"
  ],
  "locations": [
    "Hyderabad"
  ],
  "excludedSkills": [
    "Android"
  ],
  "excludedLocations": [],
  "experience": {
    "minYears": 5,
    "maxYears": null,
    "operator": "GREATER_THAN_OR_EQUAL"
  },
  "workMode": "HYBRID",
  "employmentType": "FULL_TIME",
  "company": null,
  "seniority": "SENIOR",
  "rawQuery": "Exclude Android developers",
  "compiledBooleanQuery": "(skills:\"Java\" AND skills:\"Spring Boot\") AND location:\"Hyderabad\" AND experience:>=5 AND workMode:\"HYBRID\" AND title:\"SENIOR*\" AND NOT skills:\"Android\"",
  "lastOperation": "EXCLUDE",
  "activeFilters": {
    "workMode": "HYBRID"
  },
  "userPreferences": {},
  "createdAt": "2026-11-02T12:00:00",
  "updatedAt": "2026-11-02T12:08:30",
  "expiresAt": "2026-11-02T14:08:30"
}
```

### 2. Attribute Dictionary

| Attribute | Data Type | Description |
| :--- | :--- | :--- |
| `sessionId` | `String` | Stable session identifier. |
| `contextVersion` | `Integer` | Version counter incremented on every refinement step. |
| `domain` | `SearchEntityType` | Active search domain (`CANDIDATE`, `JOB`, `COMPANY`, `DOCUMENT`, `UNIVERSAL`). |
| `skills` | `List<String>` | Active positive technical skills. |
| `jobTitles` | `List<String>` | Targeted job title keywords. |
| `locations` | `List<String>` | Active geographical locations. |
| `excludedSkills`| `List<String>` | Skills explicitly excluded using negative `NOT` clauses. |
| `experience` | `ExperienceConditionDto` | Structured experience bounds and operator (`EXACT`, `GREATER_THAN_OR_EQUAL`, `BETWEEN`, etc.). |
| `workMode` | `String` | `REMOTE`, `HYBRID`, or `ONSITE`. |
| `seniority` | `String` | `SENIOR`, `LEAD`, `STAFF`, `PRINCIPAL`, `JUNIOR`. |
| `compiledBooleanQuery`| `String` | Compiled Module 61 Boolean expression. |
| `lastOperation` | `ContextRefinementOperation`| Most recent operational refinement applied (`ADD`, `REMOVE`, `EXCLUDE`, etc.). |
| `expiresAt` | `LocalDateTime` | Expiration deadline. |

