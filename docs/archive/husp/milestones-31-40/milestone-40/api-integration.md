# HirrApp Unified Search Platform (HUSP) — Module 40 API Integration
## Backend Search API Contracts, Endpoints, and Integration Patterns for Interviewers, Company Administrators, and Company Owners

### 1. Architectural Baseline

Module 40 operates on the existing backend search endpoints in `hyrrapp-search-service` and interview management endpoints in `hyrrapp-interview-service`. No hypothetical or synthetic endpoints have been introduced.

---

### 2. Search & Scoped Retrieval Endpoints

| Endpoint | Method | Authorized Roles | Tenant Scope Enforcement |
|---|---|---|---|
| `POST /api/v1/search` | `POST` | Public (job, company); `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER`, `ADMIN` (candidate, document) | Server-side query rewriting filters documents and candidate notes to authenticated `principal.getCompanyId()`. |
| `GET /api/v1/search` | `GET` | Public / Role-Filtered | Unprivileged roles (including `INTERVIEWER`) receive public jobs and companies; candidate domain is excluded from multi-domain responses. |
| `GET /api/v1/search/candidates` | `GET` | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER`, `ADMIN` | Rejects `ROLE_INTERVIEWER` and unauthenticated callers with HTTP 403 Forbidden. |
| `GET /api/v1/search/jobs` | `GET` | Public / Multi-Tenant | Open to all roles including interviewers; departmental and company filters supported. |
| `GET /api/v1/search/autocomplete` | `GET` | Role-Aware | Candidate typeahead suggestions guarded by `CANDIDATE_AUTHORIZED_ROLES`. Interviewers receive job and company typeahead matches only. |
| `GET /api/v1/interviews` | `GET` | `INTERVIEWER`, `RECRUITER`, `COMPANY_ADMIN`, `COMPANY_OWNER` | When role is `INTERVIEWER`, filters strictly to interviews where `principal.getUserId()` is an assigned participant (`findInterviewsForInterviewer`). |

---

### 3. Request / Response Schemas

#### 3.1 Multi-Domain Search Request (`POST /api/v1/search`)

```json
{
  "query": "Senior Platform Engineer",
  "entityTypes": ["job", "company"],
  "page": 0,
  "size": 20,
  "sort": "relevance",
  "filters": {
    "workMode": "remote",
    "location": "New York"
  }
}
```

#### 3.2 Candidate Search Response (`CandidateSearchResultDto`)

Returned to authorized Company Administrators and Company Owners:

```json
{
  "id": "cand-7701",
  "userId": "usr-1092",
  "name": "Marcus Vance",
  "headline": "Senior Distributed Systems Engineer | Spring Boot, Kafka, Kubernetes",
  "location": "Austin, TX",
  "experienceYears": 9,
  "currentCompany": "CloudScale Data Corp",
  "skills": ["Java 21", "Spring Boot", "Kafka", "PostgreSQL", "OpenSearch"],
  "photoUrl": "https://cdn.hyrrapp.com/avatars/marcus-vance.jpg",
  "matchScore": 0.96
}
```

#### 3.3 Interviewer Assigned Search Response (`/api/v1/interviews`)

```json
{
  "success": true,
  "data": [
    {
      "id": 201,
      "interviewTitle": "System Design Round — Marcus Vance",
      "round": 2,
      "scheduledAt": "2026-11-04T10:00:00Z",
      "status": "SCHEDULED",
      "candidateId": 7701,
      "jobId": 1044
    }
  ],
  "page": 0,
  "size": 5,
  "totalElements": 1,
  "totalPages": 1
}
```

---

### 4. Client Error & Exception Flow

- **403 Forbidden on Restricted Candidate Domain**:
  When an interviewer navigates directly to `type=CANDIDATE`, the backend rejects the query. The frontend handles the response gracefully via `setUiState('error', 'Access Restricted', ...)` and presents guidance to switch to public job discovery.
- **403 on Cross-Tenant Infiltration**:
  If a company administrator or owner attempts to query records outside their company ID, the server rejects the request with `AccessDeniedException("Access denied: client-supplied tenantId cannot override authenticated server-side tenant context")`.
- **401 Unauthorized**:
  Prompts the user to sign in again without corrupting client state.

