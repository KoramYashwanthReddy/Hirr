# HirrApp Unified Search Platform (HUSP) — Module 72
## REST API Specification: Saved Searches & Automated Search Alerts

Base Path: `/api/v1/search/saved`

---

### 1. `GET /api/v1/search/saved`
List saved searches for the authenticated user.

**Query Parameters:**
- `domain` (optional, string): Filter by domain (`JOB`, `CANDIDATE`, `COMPANY`, `POST`).
- `alertEnabled` (optional, boolean): Filter by alert enabled status.
- `page` (optional, int, default: 0): Page number.
- `size` (optional, int, default: 20): Page size.

**Response (200 OK):**
```json
{
  "content": [
    {
      "id": 10,
      "searchId": "9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d",
      "name": "Senior Backend Engineers - Bengaluru",
      "description": "High-priority sourcing pipeline",
      "domain": "JOB",
      "ownerUserId": 1001,
      "tenantId": 0,
      "criteria": {
        "query": "Java Spring Boot",
        "location": "Bengaluru",
        "workMode": "HYBRID",
        "skills": ["Java", "Spring Boot", "Docker"]
      },
      "alertEnabled": true,
      "alertFrequency": "DAILY",
      "notificationChannel": "IN_APP_AND_EMAIL",
      "status": "ACTIVE",
      "lastExecutedAt": "2026-11-02T20:45:00",
      "nextExecutionAt": "2026-11-03T20:45:00",
      "executionCount": 5
    }
  ],
  "totalElements": 1,
  "totalPages": 1,
  "size": 20,
  "number": 0
}
```

---

### 2. `POST /api/v1/search/saved`
Create a new saved search and optionally configure automated alerts.

**Request Body:**
```json
{
  "name": "Senior Backend Engineers - Bengaluru",
  "description": "High-priority sourcing pipeline",
  "domain": "JOB",
  "criteria": {
    "query": "Java Spring Boot",
    "location": "Bengaluru",
    "skills": ["Java", "Spring Boot"]
  },
  "alertEnabled": true,
  "alertFrequency": "DAILY",
  "notificationChannel": "IN_APP_AND_EMAIL"
}
```

**Response (201 Created):**
`SavedSearchDto` object.

---

### 3. `GET /api/v1/search/saved/{searchId}`
Retrieve a single saved search definition by UUID.

---

### 4. `PUT /api/v1/search/saved/{searchId}`
Update an existing saved search name, description, or criteria.

---

### 5. `POST /api/v1/search/saved/{searchId}/duplicate`
Duplicate an existing saved search.

---

### 6. `DELETE /api/v1/search/saved/{searchId}`
Delete a saved search and cascade deletion of alert deliveries and history.

---

### 7. `POST /api/v1/search/saved/{searchId}/execute`
Execute the saved search on-demand, update execution count, and return live search results.

---

### 8. `PATCH /api/v1/search/saved/{searchId}/alert`
Update alert settings (frequency, channel, toggle enabled/disabled).

---

### 9. `GET /api/v1/search/saved/{searchId}/history`
Retrieve execution history and audit logs for this alert.

---

### 10. `POST /api/v1/search/saved/{searchId}/evaluate-now`
Manually trigger an immediate alert evaluation to check for new results and dispatch notifications if found.

