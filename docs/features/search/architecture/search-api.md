# MODULE 39 — SEARCH SERVICE API SPECIFICATION

## 1. Overview & Base Paths

* **Direct Service Port**: `8088`
* **Gateway Base Path**: `http://localhost:8080/api/v1/search`
* **Internal Service Base Path**: `http://localhost:8088/internal/v1/search`
* **Authentication**: Bearer JWT token in `Authorization` header for protected endpoints; `X-Internal-Service-Key` for internal inter-service endpoints.

---

## 2. Public & User Search Endpoints

### 2.1 Unified Global Search
* **`GET /api/v1/search`**
* **Access**: Public / Authenticated
* **Query Parameters**:
  * `q` / `query` (string, optional): Full-text search term.
  * `category` / `type` (string, optional, default: `ALL`): Filter by category (`JOBS`, `COMPANIES`, `CANDIDATES`, `ALL`).
  * `location` (string, optional): Geographic location filter.
  * `workMode` (string, optional): `REMOTE`, `HYBRID`, `ONSITE`.
  * `employmentType` (string, optional): `FULL_TIME`, `PART_TIME`, `CONTRACT`, `INTERNSHIP`.
  * `experienceLevel` / `experience` (string, optional): `ENTRY_LEVEL`, `MID_LEVEL`, `SENIOR_LEVEL`, `LEAD`, `EXECUTIVE`.
  * `salaryMin` (integer, optional): Minimum annual salary.
  * `salaryMax` (integer, optional): Maximum annual salary.
  * `skills` (string, optional): Comma-separated required skills.
  * `company` (string, optional): Company name filter.
  * `sort` (string, optional, default: `relevance`): `relevance`, `DATE`, `SALARY_HIGH`, `SALARY_LOW`.
  * `page` (integer, optional, default: `0`): Page index (0-based).
  * `size` (integer, optional, default: `20`, max: `50`): Results per page.
* **Response**:
```json
{
  "success": true,
  "message": "Search results retrieved successfully",
  "data": {
    "query": "Java",
    "categories": {
      "jobs": {
        "total": 1,
        "page": 0,
        "size": 20,
        "items": [
          {
            "id": 101,
            "title": "Staff Java Platform Architect",
            "companyName": "CloudTech Innovations",
            "companyId": 10,
            "location": "Bengaluru, India",
            "workMode": "REMOTE",
            "employmentType": "FULL_TIME",
            "experienceLevel": "LEAD",
            "department": "Engineering",
            "skills": ["Java", "Spring Boot", "Microservices", "Kafka"],
            "salaryMin": 150000,
            "salaryMax": 220000,
            "currency": "INR",
            "status": "ACTIVE",
            "postedAt": "2026-10-24T04:00:00",
            "easyApply": true,
            "applicantCount": 14,
            "score": 18.5
          }
        ]
      },
      "companies": {
        "total": 1,
        "page": 0,
        "size": 20,
        "items": [...]
      }
    },
    "totalCount": 2,
    "page": 0,
    "size": 20
  }
}
```

### 2.2 Dedicated Job Search
* **`GET /api/v1/search/jobs`**
* **Access**: Public
* **Query Parameters**: Same as global search, plus `companyId` (Long) and `easyApply` (Boolean).
* **Response**:
```json
{
  "success": true,
  "message": "Job search results retrieved successfully",
  "data": {
    "total": 1,
    "page": 0,
    "size": 20,
    "items": [...]
  }
}
```

### 2.3 Company Search
* **`GET /api/v1/search/companies`**
* **Access**: Public
* **Query Parameters**: `q`, `industry`, `location`, `page`, `size`.

### 2.4 Recruiter Candidate / Talent Search
* **`GET /api/v1/search/candidates`**
* **Access**: Restricted (`ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN`, `ROLE_COMPANY_OWNER`, `ROLE_ADMIN`, `ROLE_SUPER_ADMIN`)
* **Query Parameters**: `q`, `location`, `skills`, `minExperience`, `page`, `size`.
* **Privacy Protection**: Rejects unauthorized access with `403 Forbidden`. Filters out all candidate records with `searchable = false` or `publicProfile = false`. Never exposes resumes, phone numbers, or private documents.

### 2.5 Faceted Aggregations
* **`GET /api/v1/search/facets`**
* **Access**: Public
* **Query Parameters**: `companyId` (optional).
* **Response**:
```json
{
  "success": true,
  "message": "Search facets retrieved successfully",
  "data": {
    "workModes": [
      { "key": "REMOTE", "label": "REMOTE", "count": 14 },
      { "key": "HYBRID", "label": "HYBRID", "count": 8 }
    ],
    "employmentTypes": [
      { "key": "FULL_TIME", "label": "FULL_TIME", "count": 20 }
    ],
    "experienceLevels": [
      { "key": "SENIOR_LEVEL", "label": "SENIOR_LEVEL", "count": 10 }
    ],
    "salaryRange": {
      "min": 50000,
      "max": 250000
    }
  }
}
```

### 2.6 Autocomplete Suggestions
* **`GET /api/v1/search/suggestions`**
* **Access**: Public
* **Query Parameters**: `q` (string, required).
* **Response**:
```json
{
  "success": true,
  "message": "Search suggestions retrieved successfully",
  "data": {
    "query": "Java",
    "suggestions": {
      "JOBS": [...],
      "COMPANIES": [...]
    }
  }
}
```

### 2.7 Recent Search History
* **`GET /api/v1/search/recent`**: List caller's top 10 recent searches.
* **`POST /api/v1/search/recent`**: Save a query term to caller's history.
* **`DELETE /api/v1/search/recent`**: Clear caller's search history.

---

## 3. Internal Inter-Service Endpoints

All internal endpoints require `X-Internal-Service-Key` header matching `hyrrapp.services.internal-service-key`.

* **`POST /internal/v1/search/reindex`**: Trigger batch reindexing (`entityType`: `JOBS`, `COMPANIES`, `CANDIDATES`, or `ALL`).
* **`POST /internal/v1/search/index/job`**: Direct ingestion of a job projection.
* **`DELETE /internal/v1/search/index/job/{jobId}`**: Immediate removal / closure of a job projection.
* **`POST /internal/v1/search/index/company`**: Direct ingestion of a company projection.
* **`POST /internal/v1/search/index/candidate`**: Direct ingestion of a candidate projection.
* **`POST /internal/v1/search/events`**: Ingest an asynchronous domain event with transactional inbox deduplication.
