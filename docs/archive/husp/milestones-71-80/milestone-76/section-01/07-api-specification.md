# HUSP Module 76 — API Specification
## REST Endpoints for Suggestions & Assistance

### 1. Base URL
`GET /api/v1/search/suggestions`

---

### 2. Endpoints Summary

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/api/v1/search/suggestions/query` | Unified multi-category suggestions, spelling corrections, boolean assistance & NLP preview |
| `GET` | `/api/v1/search/suggestions/skills` | Canonical skill suggestions by prefix |
| `GET` | `/api/v1/search/suggestions/titles` | Standardized job title suggestions with seniority |
| `GET` | `/api/v1/search/suggestions/locations` | Canonical location suggestions with hierarchy |
| `GET` | `/api/v1/search/suggestions/filters` | Dynamic filter syntax suggestions (`field:value`) |
| `GET` | `/api/v1/search/suggestions/recent` | Authenticated user recent query suggestions |
| `POST` | `/api/v1/search/suggestions/boolean-assistance` | Live Boolean grammar inspection and next-token hints |
| `POST` | `/api/v1/search/suggestions/nlp-assistance` | Deterministic natural language query interpretation |
| `POST` | `/api/v1/search/suggestions/contextual` | Context-aware complementary skill and filter suggestions |

---

### 3. Detailed Endpoint Contracts

#### `GET /api/v1/search/suggestions/query`
- **Query Parameters**:
  - `query` (string, optional): Input search prefix.
  - `category` (string, optional, default: `ALL`): Filter by category (`SKILL`, `JOB_TITLE`, `LOCATION`, `FILTER_SUGGESTION`, `RECENT_QUERY`).
  - `domain` (string, optional, default: `JOB`): Domain code (`JOB`, `CANDIDATE`).
  - `limit` (integer, optional, default: 10, max: 30): Max results.
- **Sample Response**:
```json
{
  "success": true,
  "message": "Success",
  "data": {
    "query": "Jav",
    "category": "ALL",
    "suggestions": [
      {
        "id": "skill_java",
        "text": "Java",
        "displayText": "Java (Language)",
        "category": "SKILL",
        "matchType": "EXACT",
        "highlight": "<mark>Jav</mark>a",
        "replacementText": "Java",
        "score": 1.0,
        "metadata": {
          "skillCategory": "LANGUAGE",
          "canonical": true
        }
      },
      {
        "id": "title_java_developer",
        "text": "Java Developer",
        "displayText": "Java Developer (MID)",
        "category": "JOB_TITLE",
        "matchType": "PREFIX",
        "highlight": "<mark>Jav</mark>a Developer",
        "replacementText": "\"Java Developer\"",
        "score": 0.88,
        "metadata": {
          "seniority": "MID",
          "function": "SOFTWARE_ENGINEERING"
        }
      }
    ],
    "corrections": [],
    "booleanAssistance": null,
    "nlpPreview": null,
    "totalMatches": 2,
    "durationMs": 3
  }
}
```

#### `POST /api/v1/search/suggestions/boolean-assistance`
- **Request Body**:
```json
{
  "query": "Java AND",
  "cursorPosition": 8
}
```
- **Response**:
```json
{
  "success": true,
  "data": {
    "query": "Java AND",
    "isValid": false,
    "syntaxError": "Dangling operator 'AND' at end of query.",
    "nextExpectedTokens": ["TERM", "PHRASE", "(", "NOT"],
    "suggestedOperators": [],
    "normalizedQuery": "Java AND",
    "unclosedParentheses": 0,
    "unclosedQuotes": false
  }
}
```

#### `POST /api/v1/search/suggestions/nlp-assistance`
- **Request Body**:
```json
{
  "query": "Java developers with 3 years experience in Hyderabad"
}
```
- **Response**:
```json
{
  "success": true,
  "data": {
    "rawQuery": "Java developers with 3 years experience in Hyderabad",
    "isNaturalLanguage": true,
    "detectedIntent": "FIND_CANDIDATES",
    "extractedTitle": "Java Developer",
    "extractedSkills": ["Java"],
    "minExperience": 3,
    "maxExperience": null,
    "extractedLocation": "Hyderabad",
    "extractedEmploymentType": null,
    "suggestedStructuredQuery": "title:\"Java Developer\" AND skill:\"Java\" AND experience>=3 AND location:\"Hyderabad\"",
    "confidence": 0.95
  }
}
```

