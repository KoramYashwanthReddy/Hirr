# MODULE 05: REQUEST AND RESPONSE CONTRACT STANDARDS

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 05 — Search API Standards and Implementation Conventions  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Request Contract Conventions

Search requests across HUSP endpoints utilize URL query parameters for GET retrieval operations and JSON request bodies for state mutations.

### A. Global Search Request Parameters (`GET /api/v1/search`)

| Parameter | Type | Required | Default | Validation & Bounds | Description |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `q` / `query` | String | No | `""` | Max 200 chars, sanitized | Free-text search term |
| `category` / `type` | String | No | `"ALL"` | Enum: `ALL`, `JOBS`, `COMPANIES`, `CANDIDATES` | Target search category |
| `location` | String | No | `null` | Max 100 chars | City, state, or remote keyword |
| `workMode` | String | No | `null` | Enum: `REMOTE`, `HYBRID`, `ON_SITE` | Workplace flexibility model |
| `employmentType` | String | No | `null` | Enum: `FULL_TIME`, `PART_TIME`, `CONTRACT`, `INTERNSHIP` | Employment arrangement |
| `experienceLevel` | String | No | `null` | Enum: `ENTRY`, `MID`, `SENIOR`, `LEAD`, `EXECUTIVE` | Professional experience tier |
| `salaryMin` | Integer | No | `null` | Range: `0 <= val <= 1,000,000` | Minimum base compensation |
| `salaryMax` | Integer | No | `null` | Range: `val >= salaryMin` | Maximum base compensation |
| `skills` | String | No | `null` | Max 250 chars (comma-separated) | Skill keywords (e.g. `Java,Spring,PostgreSQL`) |
| `company` | String | No | `null` | Max 100 chars | Company name text filter |
| `companyId` | Long | No | `null` | Positive integer | Filter to specific employer tenant |
| `sort` | String | No | `"relevance"` | Allowlist: `relevance`, `date_desc`, `salary_desc`, `salary_asc` | Deterministic ordering |
| `page` | Integer | No | `0` | Min 0, Max 500 | 0-indexed page number |
| `size` | Integer | No | `20` | Min 1, Max 50 | Bounded page size |

---

## 2. Standardized Response Envelope (`ApiResponse<T>`)

Every API endpoint across HUSP returns the canonical HirrApp response envelope:

```json
{
  "success": true,
  "code": "SUCCESS",
  "message": "Search results retrieved successfully",
  "data": { ... },
  "timestamp": "2026-11-01T20:30:00"
}
```

### Response Envelope Fields:
- **`success`** (`boolean`): True for 2xx responses, false for 4xx/5xx errors.
- **`code`** (`String`): Machine-readable status code (`SUCCESS`, `VALIDATION_ERROR`, `RESOURCE_NOT_FOUND`, `ACCESS_DENIED`, `INTERNAL_SERVER_ERROR`).
- **`message`** (`String`): Human-readable safe summary message.
- **`data`** (`T`): Generic payload container. Null on error or when operation produces no content.
- **`timestamp`** (`LocalDateTime`): ISO-8601 server timestamp when response was generated.

---

## 3. Data Transfer Object (DTO) Models

### A. Global Search Response (`GlobalSearchResponse`)
```json
{
  "query": "senior java engineer",
  "totalCount": 42,
  "page": 0,
  "size": 20,
  "categories": {
    "JOBS": {
      "total": 35,
      "page": 0,
      "size": 20,
      "items": [
        {
          "id": 101,
          "title": "Senior Java 21 Engineer",
          "companyName": "TechCorp Global",
          "location": "Bengaluru, India",
          "workMode": "REMOTE",
          "employmentType": "FULL_TIME",
          "salaryMin": 1800000,
          "salaryMax": 2800000,
          "requiredSkills": ["Java", "Spring Boot", "Kafka"],
          "relevanceScore": 0.94
        }
      ]
    },
    "COMPANIES": {
      "total": 7,
      "page": 0,
      "size": 20,
      "items": [
        {
          "id": 501,
          "name": "TechCorp Global",
          "industry": "Information Technology",
          "location": "Bengaluru, India",
          "verified": true
        }
      ]
    }
  }
}
```

### B. Category Result DTO (`CategoryResultDto`)
Encapsulates single-domain pagination and item collections:
- `total` (long): Bounded or exact matching record count.
- `page` (int): 0-indexed current page.
- `size` (int): Page capacity.
- `items` (`List<?>`): Sanitized domain result DTOs.

