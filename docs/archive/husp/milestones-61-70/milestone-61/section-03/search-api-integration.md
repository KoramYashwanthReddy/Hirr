# HUSP Module 61 — Search API Integration

## 1. REST API Contract

Boolean search capabilities are accessible via the existing canonical endpoint:

```http
GET /api/v1/search/unified?q={query}&type={domain}&page={page}&size={size}&sort={sort}
```

### 1.1 Headers
- `Authorization: Bearer <jwt-token>` (Required)
- `X-Tenant-Id: <tenant-uuid>` (Optional override if multi-tenant header configured, otherwise extracted from JWT claims)

### 1.2 Query Parameters
- `q`: String (up to 200 characters) containing keywords, phrases, or Boolean expressions.
- `type`: Target domain: `ALL`, `CANDIDATE`, `JOB`, `COMPANY`, `DOCUMENT`.
- `page`: 0-indexed page number (default: 0).
- `size`: Page size (default: 20, max: 100).
- `sort`: Sort dimension: `relevance`, `recent`, `title`.

---

## 2. API Responses

### 2.1 Successful Response (HTTP 200 OK)
```json
{
  "success": true,
  "message": "Search completed successfully",
  "data": {
    "totalMatches": 25,
    "page": 0,
    "size": 20,
    "totalPages": 2,
    "hasMore": true,
    "items": [
      {
        "id": "cand-001",
        "entityType": "CANDIDATE",
        "title": "Senior Java Developer",
        "score": 8.42,
        "highlights": {
          "skills": ["<em>Java</em>", "<em>Spring Boot</em>"]
        }
      }
    ],
    "counts": {
      "all": 25,
      "candidate": 10,
      "job": 8,
      "company": 4,
      "document": 3
    }
  }
}
```

### 2.2 Validation Error Response (HTTP 400 Bad Request)
```json
{
  "success": false,
  "status": 400,
  "errorCode": "VALIDATION_FAILED",
  "message": "The search query contains a syntax error: unclosed double quote starting at position 10.",
  "errors": [
    {
      "field": "query",
      "message": "The search query contains a syntax error: unclosed double quote starting at position 10."
    }
  ],
  "timestamp": "2026-11-02T16:15:00Z"
}
```

