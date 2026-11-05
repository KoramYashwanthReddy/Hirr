# HUSP Module 77 — API Specification

## REST API Endpoints and Data Transfer Objects

### 1. Base URL & Common Headers

- **Base URL**: `/api/v1/search/highlighting`
- **Security**: Authenticated bearer token or session cookie. `UserPrincipal` (monolith) / `SearchPrincipal` (search microservice).
- **Format**: JSON (`application/json`).
- **Response Wrapper**: Standard `ApiResponse<T>` with `success`, `message`, `data`, `timestamp`.

---

### 2. Endpoints Overview

| Method | Endpoint | Description | Request Body | Response Body |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/snippets` | Generate highlighting and snippets for a single item. | `HighlightRequest` | `ApiResponse<HighlightEvidenceDto>` |
| `POST` | `/batch` | Generate highlighting and snippets for multiple search results in a single pass. | `HighlightBatchRequest` | `ApiResponse<HighlightBatchResponse>` |
| `GET` | `/config` | Retrieve current highlighting system configuration, bounds, and authorized fields. | None | `ApiResponse<SearchHighlightConfig>` |

---

### 3. Detailed Endpoint Contracts

#### A. Single Item Highlighting: `POST /api/v1/search/highlighting/snippets`
```json
// Request
{
  "query": "Java AND Kubernetes NOT Python",
  "domain": "CANDIDATE",
  "resultId": "cand_123",
  "fields": {
    "headline": "Lead Java Engineer with Cloud Platform experience",
    "skills": "Java, Spring, Kubernetes, Docker",
    "summary": "10 years building distributed backends in Java and Kubernetes."
  },
  "maxSnippets": 2,
  "maxSnippetLength": 140
}

// Response
{
  "success": true,
  "message": "Search highlights generated successfully",
  "data": {
    "resultId": "cand_123",
    "matchedKeywords": ["Java", "Kubernetes"],
    "matchedPhrases": [],
    "matchedSkills": ["Java", "Kubernetes"],
    "matchedTitles": [],
    "matchedLocations": [],
    "snippets": [
      {
        "field": "headline",
        "snippetText": "Lead Java Engineer with Cloud Platform experience",
        "snippetHtml": "Lead <mark class=\"srch-hl srch-hl-keyword\">Java</mark> Engineer with Cloud Platform experience",
        "segments": [
          { "text": "Lead ", "matched": false },
          { "text": "Java", "matched": true, "matchType": "KEYWORD", "term": "java", "field": "headline" },
          { "text": " Engineer with Cloud Platform experience", "matched": false }
        ],
        "matchCount": 1,
        "startOffset": 0,
        "endOffset": 50,
        "snippetIndex": 0
      }
    ],
    "fieldMatches": {
      "headline": ["Java"],
      "skills": ["Java", "Kubernetes"],
      "summary": ["Java", "Kubernetes"]
    },
    "totalMatchCount": 5,
    "evidenceSummary": "Matched 2 terms across headline, skills, summary: [Java, Kubernetes]."
  }
}
```

#### B. Batch Highlighting: `POST /api/v1/search/highlighting/batch`
- **Purpose**: Efficient single-pass execution across search result pages. Query parsing and token extraction is executed **once** and reused across all items in `items`.
```json
// Request
{
  "query": "\"Senior Software Engineer\" AND React",
  "domain": "JOB",
  "items": [
    {
      "resultId": "job_1",
      "fields": { "title": "Senior Software Engineer", "description": "Seeking a Senior Software Engineer with strong React skills." }
    },
    {
      "resultId": "job_2",
      "fields": { "title": "Frontend Lead", "description": "Modern React frontend architecture." }
    }
  ],
  "maxSnippets": 2,
  "maxSnippetLength": 140
}

// Response
{
  "success": true,
  "message": "Batch search highlights generated successfully",
  "data": {
    "query": "\"Senior Software Engineer\" AND React",
    "domain": "JOB",
    "items": [ ... ],
    "totalItems": 2,
    "durationMs": 3
  }
}
```

#### C. Configuration: `GET /api/v1/search/highlighting/config`
```json
{
  "success": true,
  "message": "Search highlight configuration retrieved successfully",
  "data": {
    "maxSnippetLength": 140,
    "maxSnippetsPerField": 2,
    "preTag": "<mark class=\"srch-hl\">",
    "postTag": "</mark>",
    "highlightFields": ["currentCompany", "department", "description", "experienceLevel", "experienceYears", "headline", "location", "skills", "summary", "title"],
    "exactPhraseEnabled": true,
    "booleanAware": true,
    "fieldAuthorizationEnforced": true
  }
}
```

