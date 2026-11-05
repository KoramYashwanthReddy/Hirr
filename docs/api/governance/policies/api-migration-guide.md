# HirrApp API Migration Guide

## 1. Overview for API Consumers

This migration guide assists frontend developers, ATS integration partners, and internal service teams in upgrading their client applications from legacy, unversioned HirrApp endpoints to the canonical `/api/v1/...` REST API contracts.

HirrApp enforces the RFC-8594 HTTP Deprecation standard. Endpoints flagged as deprecated will emit `Deprecation: true` and `Sunset: <date>` HTTP headers. When an endpoint reaches its sunset date, it transitions to `RETIRED` and returns **HTTP 410 Gone**.

---

## 2. Core Endpoint Migration Mapping

| Domain | Legacy Endpoint | Successor (Active v1) Endpoint | Sunset Target | Key Contract Differences |
|---|---|---|---|---|
| **Jobs Listing** | `GET /api/jobs` | `GET /api/v1/jobs` | 2026-12-01 | Standardized query parameters, ISO-8601 timestamps, explicit `Page<JobDto>` pagination wrapper. |
| **Job Creation** | `POST /api/jobs` | `POST /api/v1/jobs` | 2026-12-01 | Enforces `JobCreateRequest` with strict validation constraints on salary ranges and required skills. |
| **Job Search** | `GET /api/jobs/search` | `GET /api/v1/jobs/search` | Active | Advanced Elasticsearch & PostgreSQL filter support. |
| **Applications** | `POST /api/applications` | `POST /api/v1/applications` | 2027-01-15 | Standardized application envelope with transactional outbox event emission (`JOB_APPLIED`). |
| **Application Apply** | `POST /api/applications/apply` | `POST /api/v1/applications/service/apply` | Active | Microservices-ready application submission with resume virus scanning. |
| **Candidate Profile** | `GET /api/profile` | `GET /api/v1/profile` | 2026-11-30 | Enforces workspace and candidate tenant scoping. |
| **Interviews** | `GET /api/interviews` | `GET /api/v1/interviews` | 2026-12-31 | Unified calendar slot model with conflict detection. |
| **Subscriptions** | `GET /api/subscriptions/current`| `GET /api/v1/subscriptions/current` | 2027-02-01 | Encapsulates workspace entitlements and active seat allocations. |

---

## 3. Frontend Client Migration (Vanilla JavaScript)

### 3.1 Using the Standard `http-client.js`
All web UI components in HirrApp must consume endpoints through `/static/js/api/http-client.js`.

#### Before (Legacy Unversioned Direct Fetch):
```javascript
// DEPRECATED: Directly fetching unversioned endpoint
fetch('/api/jobs?page=0&size=10', {
  headers: {
    'Authorization': 'Bearer ' + token
  }
})
.then(res => res.json())
.then(data => renderJobs(data));
```

#### After (Standardized Client with v1 Route):
```javascript
import { httpClient } from '/static/js/api/http-client.js';

// RECOMMENDED: Versioned endpoint using centralized client
httpClient.get('/api/v1/jobs', { page: 0, size: 10 })
  .then(response => {
    if (response.success) {
      renderJobs(response.data);
    }
  })
  .catch(err => {
    handleApiError(err);
  });
```

### 3.2 Handling Deprecation Warnings & Custom Events
The updated `http-client.js` dispatches an `api:deprecated` custom DOM event whenever a response includes a `Deprecation: true` header. UI components or developer tools can monitor this globally:

```javascript
window.addEventListener('api:deprecated', (event) => {
  const { endpoint, sunset, successor } = event.detail;
  console.warn(`[API Notice] ${endpoint} will be retired on ${sunset}. Please migrate to ${successor}.`);
});
```

### 3.3 Handling 410 Gone Responses
When an endpoint is retired, the server responds with HTTP 410 Gone and structured error payload:
```json
{
  "code": "API_RETIRED",
  "message": "Endpoint 'GET /api/jobs' has been retired and is no longer available.",
  "status": 410,
  "successor": "/api/v1/jobs",
  "documentation": "https://docs.hyrrapp.com/api/migration"
}
```
Client handling:
```javascript
if (error.status === 410 && error.successor) {
  showToastWarning("This feature has been upgraded. Refreshing with updated endpoints...");
  // Automatically fallback to successor or redirect
  window.location.reload();
}
```

---

## 4. External ATS & Partner Integration Migration

For external systems (e.g., Greenhouse, Lever, Workday integrations):
1. **API Key / OAuth2 Bearer Tokens**:
   Authentication credentials remain 100% valid across `/api/v1/` endpoints. No re-issuance of tokens is needed.
2. **Payload Parsing**:
   Ensure JSON deserializers have unknown property rejection disabled.
3. **Webhook Subscriptions**:
   Verify webhook receivers consume the versioned webhook endpoints (`/api/v1/webhooks/ats/...`) or check payload `schemaVersion`.
