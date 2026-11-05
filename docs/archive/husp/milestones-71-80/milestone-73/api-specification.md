# HUSP Module 73 — REST API Specification

## 1. Search History Endpoints (`/api/v1/search/history`)

| Method | Endpoint | Description | Auth Required |
|---|---|---|---|
| `GET` | `/api/v1/search/history` | Retrieve paginated and filtered search history | Yes |
| `POST` | `/api/v1/search/history` | Record a search execution entry | Yes |
| `GET` | `/api/v1/search/history/{id}` | Inspect details of a single execution history | Yes |
| `POST` | `/api/v1/search/history/{id}/re-execute` | Safely re-execute search with current permissions | Yes |
| `DELETE` | `/api/v1/search/history/{id}` | Delete a single history item (owner only) | Yes |
| `DELETE` | `/api/v1/search/history` | Clear entire search history for caller | Yes |
| `POST` | `/api/v1/search/history/prune?retentionDays=90` | Prune records older than retention threshold | Admin / System |

### Request: `POST /api/v1/search/history`
```json
{
  "query": "Staff Distributed Systems Architect",
  "domain": "CANDIDATE",
  "status": "SUCCESS",
  "resultsCount": 12,
  "durationMs": 64,
  "executionSource": "DIRECT_SEARCH",
  "criteria": {
    "query": "Staff Distributed Systems Architect",
    "domain": "CANDIDATE",
    "location": "Bengaluru",
    "skills": ["Distributed Systems", "Kubernetes", "gRPC"],
    "workMode": "Hybrid"
  }
}
```

---

## 2. Search Template Endpoints (`/api/v1/search/templates`)

| Method | Endpoint | Description | Auth Required |
|---|---|---|---|
| `GET` | `/api/v1/search/templates` | Retrieve reusable search templates | Yes |
| `POST` | `/api/v1/search/templates` | Create a new reusable search template | Yes |
| `GET` | `/api/v1/search/templates/{id}` | Get template by ID | Yes |
| `PUT` | `/api/v1/search/templates/{id}` | Update template (increments version) | Yes |
| `POST` | `/api/v1/search/templates/{id}/duplicate` | Duplicate template as copy | Yes |
| `DELETE` | `/api/v1/search/templates/{id}` | Delete template (owner only) | Yes |
| `POST` | `/api/v1/search/templates/{id}/execute` | Execute search with template criteria | Yes |
| `POST` | `/api/v1/search/templates/{id}/create-saved-search` | Bridge to Module 72 Saved Search & Alert | Yes |
| `POST` | `/api/v1/search/templates/validate` | Validate template criteria definition | Yes |

### Request: `POST /api/v1/search/templates`
```json
{
  "name": "Senior Java / Spring Boot Engineer Requisition",
  "description": "Standard requisition template for platform engineering teams",
  "category": "ENGINEERING",
  "defaultDomain": "CANDIDATE",
  "targetRoleTitle": "Senior Backend Engineer",
  "tags": ["java", "spring-boot", "backend", "platform"],
  "criteria": {
    "query": "Java Spring Boot",
    "domain": "CANDIDATE",
    "location": "Bengaluru",
    "skills": ["Java", "Spring Boot", "PostgreSQL"],
    "workMode": "Hybrid"
  }
}
```

