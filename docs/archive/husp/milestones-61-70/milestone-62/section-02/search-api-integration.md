# HUSP Module 62 — Search API Integration

## 1. API Endpoints Overview

All primary HUSP search endpoints seamlessly integrate deterministic natural language interpretation:

1. **Global Multi-Domain Search**:
   - `GET /api/v1/search/global?q={query}&domain={domain}&page={page}&size={size}`
2. **Unified Search**:
   - `POST /api/v1/search/unified` (Accepts `UnifiedSearchRequestDto`)
3. **Domain-Specific Discovery**:
   - `GET /api/v1/search/candidates`
   - `GET /api/v1/search/jobs`
   - `GET /api/v1/search/companies`
   - `GET /api/v1/search/documents`

---

## 2. Request & Response Lifecycle

### 2.1 Request Processing Flow

1. Incoming query parameter `q` arrives at `SearchController`.
2. Passed to `UnifiedSearchRequestValidator.validateGlobalSearchRequest(...)`:
   - Checks if `q` contains natural language triggers.
   - If triggered, invokes `DeterministicNaturalLanguageSearchService.interpret(q)`.
   - Populates `interpretation` on `ValidatedSearchCriteria`.
   - If compiled Boolean query is produced, compiles AST via `BooleanSearchService.parseToAst(...)`.
3. Executed by `SearchServiceImpl`:
   - Applies extracted domain, filters (location, skills, work mode, experience range), and compiled Boolean AST to OpenSearch queries.
   - Attaches `DeterministicQueryInterpretationDto` to the outbound `GlobalSearchResponse` or `UnifiedSearchResponse`.

### 2.2 Response Contract Example

```http
HTTP/1.1 200 OK
Content-Type: application/json

{
  "query": "Find Java developers with 3 years of experience in Hyderabad.",
  "domain": "CANDIDATE",
  "totalMatches": 24,
  "page": 0,
  "pageSize": 20,
  "interpretation": {
    "rawQuery": "Find Java developers with 3 years of experience in Hyderabad.",
    "intent": "CANDIDATE_DISCOVERY",
    "confidenceState": "EXACT_MATCH",
    "extractedTitles": ["Java Developer"],
    "extractedSkills": ["Java"],
    "extractedLocations": ["Hyderabad"],
    "extractedWorkModes": [],
    "extractedSeniority": [],
    "extractedEducation": [],
    "experienceCondition": {
      "operator": "EXACT",
      "minYears": 3,
      "maxYears": 3,
      "rawExpression": "3 years of experience"
    },
    "compiledBooleanQuery": "\"Java Developer\" AND Java",
    "userFacingSummary": "Showing candidates with skill Java, title Java Developer, experience 3 yrs, in Hyderabad",
    "matchedRules": [
      "INTENT_RULE: CANDIDATE_DISCOVERY",
      "TITLE_RULE: Java Developer",
      "SKILL_RULE: Java",
      "EXPERIENCE_RULE: 3 yrs",
      "LOCATION_RULE: Hyderabad"
    ]
  },
  "candidates": [ ... ],
  "jobs": [],
  "companies": [],
  "documents": []
}
```

