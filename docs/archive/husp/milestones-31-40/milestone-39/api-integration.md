# HirrApp Unified Search Platform (HUSP) — Module 39 API Integration
## Backend Search API Contracts, Payload Schemas, and Endpoints for Recruiters and Hiring Managers

### 1. Overview

Module 39 integrates the frontend search components with the backend HUSP search APIs running on Spring Boot 3.4.1 / Java 21 (`hyrrapp-search-service`). All endpoints enforce central search authorization (Module 37) and tenant-level data governance.

---

### 2. Primary Endpoints Summary

| Endpoint | Method | Security Scope | Purpose |
|---|---|---|---|
| `/api/v1/search` | `GET` / `POST` | Public / Role-Filtered | Unified multi-domain search across Candidates, Jobs, Companies, and Documents. |
| `/api/v1/search/candidates` | `GET` / `POST` | `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`, `ROLE_ADMIN` | Dedicated candidate talent pool search with AI match ranking. |
| `/api/v1/search/jobs` | `GET` | Public / Multi-Tenant | Job opening search supporting recruiter department filters. |
| `/api/v1/search/documents` | `GET` | `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`, `ROLE_ADMIN` | Recruitment document search scoped to tenant. |
| `/api/v1/search/autocomplete` | `GET` | Role-Aware Typeahead | Prefix and fuzzy autocomplete across authorized domains. |
| `/api/v1/recommendations/candidates/{id}/save` | `POST` | `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER` | Recruiter candidate shortlisting action. |

---

### 3. API Request & Response Contracts

#### 3.1 Unified Search Request (`POST /api/v1/search`)

```json
{
  "query": "Full Stack Java",
  "domain": "CANDIDATE",
  "page": 0,
  "size": 20,
  "sort": "relevance",
  "filters": {
    "location": "San Francisco",
    "experience": "5+",
    "skills": ["Java", "Spring Boot", "React"]
  }
}
```

#### 3.2 Candidate Search Response Payload (`CandidateSearchResultDto`)

```json
{
  "totalCount": 42,
  "page": 0,
  "size": 20,
  "hasMore": true,
  "categories": {
    "candidates": {
      "total": 42,
      "items": [
        {
          "id": "cand-90210",
          "userId": "usr-8821",
          "name": "Sarah Chen",
          "headline": "Lead Full Stack Engineer | Java 21, React, Cloud Architecture",
          "location": "San Francisco, CA",
          "experienceYears": 8,
          "currentCompany": "FinTech Innovations Inc.",
          "skills": ["Java", "Spring Boot", "React", "OpenSearch", "Kubernetes"],
          "photoUrl": "https://cdn.hyrrapp.com/avatars/sarah-chen.jpg",
          "matchScore": 0.94
        }
      ]
    }
  }
}
```

#### 3.3 Requisition / Job Search Response Payload (`JobSearchResultDto`)

```json
{
  "id": "job-1044",
  "title": "Senior Backend Architect",
  "company": "TechGlobal Corp",
  "department": "Core Platform Engineering",
  "location": "Remote - US",
  "workMode": "remote",
  "employmentType": "FULL_TIME",
  "experienceLevel": "SENIOR_LEVEL",
  "salaryMin": 180000,
  "salaryMax": 230000,
  "currency": "USD",
  "easyApply": true,
  "skills": ["Java 21", "Distributed Systems", "Kafka", "PostgreSQL"]
}
```

#### 3.4 Recruitment Document Search Response Payload (`DocumentSearchResultDto`)

```json
{
  "id": "doc-5501",
  "title": "Sarah Chen - Technical Verification Packet.pdf",
  "originalFilename": "Sarah_Chen_Tech_Assessment_2026.pdf",
  "category": "VERIFICATION_PACKET",
  "documentCategory": "ASSESSMENT",
  "fileSize": 1258291,
  "verificationStatus": "VERIFIED",
  "candidateId": "cand-90210",
  "candidateName": "Sarah Chen",
  "snippet": "...demonstrated comprehensive mastery of Java 21 concurrency constructs, virtual threads, and Spring Boot auto-configuration...",
  "updatedAt": "2026-10-28T14:30:00Z"
}
```

---

### 4. Client-Side Error & Exception Handling

- **401 Unauthorized**: User session expired. The frontend notifies the user and presents a clean "Sign In" redirect button.
- **403 Forbidden**: Domain access restricted. For non-recruiter roles attempting to access candidate or document domains, the frontend presents an "Access Restricted" view with quick-switch buttons to "Browse Open Jobs" or "Explore Companies".
- **400 / 422 Validation Error**: Display user-friendly notification without breaking layout.
- **500 / Network Error**: Surfaces a clean retry button triggering `executeSearch()`.

