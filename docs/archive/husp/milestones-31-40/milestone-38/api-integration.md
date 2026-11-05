# Module 38 — API Integration and Backend Contract Alignment

## 1. Scope
This document details how Module 38's candidate search experience consumes and aligns with the Hirr Unified Search Platform (HUSP) backend APIs.

---

## 2. API Endpoints Consumed

### 2.1 Unified Search Execution
- **Endpoint**: `GET /api/v1/search` / `POST /api/v1/search`
- **Controller**: `com.hyrrapp.search.controller.GlobalSearchController`
- **Request Parameters**:
  - `q`: Search query string
  - `type`: Search domain (`ALL`, `JOB`, `COMPANY`, `CANDIDATE`, `DOCUMENT`)
  - `page`: Zero-based page index
  - `size`: Page size (default 20)
  - `sort`: Sort criteria (`relevance`, `recent`, `title`)
  - `location`: Free-text location filter
  - `workMode`: Work mode filter (`onsite`, `hybrid`, `remote`)
  - `company`: Company name filter
  - `experience`: Experience level filter (`entry`, `mid`, `senior`, `lead`)
- **Response Format**:
  ```json
  {
    "status": 200,
    "data": {
      "query": "Full Stack",
      "activeDomain": "ALL",
      "totalCount": 42,
      "categories": {
        "jobs": {
          "total": 30,
          "items": [
            {
              "id": "job-101",
              "title": "Full Stack Java Developer",
              "company": "Tech Corp",
              "companyLogo": "https://example.com/logo.png",
              "location": "Bengaluru",
              "workMode": "hybrid",
              "employmentType": "FULL_TIME",
              "experienceLevel": "MID",
              "salaryRange": "₹15,00,000 - ₹25,00,000",
              "skills": ["Java", "Spring Boot", "React", "PostgreSQL"],
              "easyApply": true
            }
          ]
        },
        "companies": {
          "total": 12,
          "items": [
            {
              "id": "comp-50",
              "name": "Tech Corp",
              "industry": "Software & Technology",
              "location": "Bengaluru, India",
              "activeJobsCount": 8,
              "verified": true
            }
          ]
        }
      }
    }
  }
  ```

### 2.2 Autocomplete & Suggestions
- `GET /api/v1/search/autocomplete?q={q}&domain={domain}&limit=8` (Module 32)
- `GET /api/v1/search/query-suggestions?q={q}&category={category}&limit=5` (Module 33)
- `GET /api/v1/search/popular?category={category}&limit=5` (Module 33)
- `GET /api/v1/search/recent?limit=6` (Module 33)

---

## 3. Error Handling Contracts

| HTTP Status | Error Cause | Module 38 Frontend Presentation & Action |
|---|---|---|
| **403 Forbidden** | Non-recruiter requesting `CANDIDATE` or `DOCUMENT` domain | Displays "Access Restricted" with explanation and "Browse Open Jobs" / "Explore Companies" buttons |
| **401 Unauthorized** | Token expired or absent | Displays "Session Expired" with direct "Sign In" link to `/auth/login/` |
| **500 / Network Error** | Transient OpenSearch or network disruption | Displays "Search is temporarily unavailable" with "Retry Search" button |
| **Partial (200 with `partialResults: true`)** | Transient delay in secondary index | Displays yellow warning banner: "Some search services experienced transient delays. Showing available results." |

---

## 4. Security & Sanitization
All fields rendered dynamically from API responses (`job.title`, `compName`, `location`, `salaryRange`, `skills`, `industry`) pass through `escapeHtml()` prior to DOM insertion, preventing DOM-based Cross-Site Scripting (XSS).

