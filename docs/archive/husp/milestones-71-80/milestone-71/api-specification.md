# Hirr Unified Search Platform (HUSP) — Module 71
## REST API Specification

### Base Path: `/api/v1/search/preferences`

All endpoints require standard Bearer token authentication. Preferences are strictly bound to the authenticated user's ID.

---

### 1. Retrieve Current Search Preferences
- **Method**: `GET /api/v1/search/preferences`
- **Response**: `200 OK`
```json
{
  "success": true,
  "message": "User search preferences retrieved successfully",
  "data": {
    "userId": 42,
    "personalizationEnabled": true,
    "preferredLocations": ["Bengaluru", "Remote"],
    "remoteOnly": false,
    "locationBoostWeight": 0.25,
    "preferredEmploymentTypes": ["FULL_TIME", "CONTRACT"],
    "employmentBoostWeight": 0.20,
    "minExperienceYears": 3,
    "maxExperienceYears": 8,
    "experienceBoostWeight": 0.20,
    "preferredSkills": ["Java", "Spring Boot", "Kubernetes"],
    "requiredSkills": ["Java"],
    "skillBoostWeight": 0.35,
    "preferredIndustries": ["Software & IT", "Fintech"],
    "preferredDepartments": ["Platform Engineering"],
    "industryBoostWeight": 0.15,
    "defaultSort": "relevance",
    "defaultPageSize": 20,
    "defaultDomain": "JOB",
    "filterSidebarDefaultOpen": true,
    "compactCardView": false,
    "updatedAt": "2026-11-02T20:30:00Z"
  }
}
```

---

### 2. Update Full Search Preferences
- **Method**: `PUT /api/v1/search/preferences`
- **Request Body**: `SearchPreferencesDto` (all preference fields)
- **Response**: `200 OK`

---

### 3. Update Specific Preference Category
- **Method**: `PATCH /api/v1/search/preferences/category/{category}`
- **Path Parameter**: `category` (`LOCATION`, `EMPLOYMENT`, `EXPERIENCE`, `SKILLS`, `INDUSTRY`, `PRESENTATION`)
- **Request Body**:
```json
{
  "category": "LOCATION",
  "values": {
    "preferredLocations": ["Hyderabad", "Remote"],
    "remoteOnly": true,
    "locationBoostWeight": 0.40
  }
}
```
- **Response**: `200 OK`

---

### 4. Reset Preferences to Defaults
- **Method**: `DELETE /api/v1/search/preferences`
- **Response**: `200 OK` (resets all fields to platform default values)

---

### 5. Master Personalization Toggle
- **Method**: `POST /api/v1/search/preferences/toggle?enabled=true|false`
- **Response**: `200 OK`

---

### 6. Preview Personalization Score Impact
- **Method**: `POST /api/v1/search/preferences/preview`
- **Request Body**:
```json
{
  "candidateAttributes": {
    "baselineScore": 75.0,
    "location": "Bengaluru",
    "skills": ["Java", "Spring Boot"],
    "experienceYears": 5
  },
  "queryFilters": {
    "location": "Bengaluru"
  }
}
```
- **Response**: `200 OK`
```json
{
  "success": true,
  "data": {
    "baselineScore": 75.0,
    "personalizationBoost": 8.5,
    "finalScore": 83.5,
    "appliedReasons": [
      "Matched preferred skills (Java, Spring Boot): +5.0",
      "Matched target experience band (5 years): +3.5"
    ],
    "suppressedCategories": [
      "LOCATION"
    ]
  }
}
```

---

### 7. Get Effective Preferences Under Query Context
- **Method**: `GET /api/v1/search/preferences/effective?query=...&location=...`
- **Response**: `200 OK`
```json
{
  "success": true,
  "data": {
    "personalizationEnabled": true,
    "effectiveValues": {
      "skills": ["Java", "Spring Boot"],
      "employment": ["FULL_TIME"]
    },
    "overriddenCategories": ["LOCATION"]
  }
}
```

