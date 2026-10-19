# HIRRAPP — RECOMMENDATION ENGINE
# MODULE 06: REST API & SECURITY SPECIFICATION

## 1. Endpoints Overview

All recommendation preference endpoints are routed under `/api/v1/recommendations/preferences` and require authentication.

| Method | Endpoint | Description | Request Body | Response Status | Response Body |
|---|---|---|---|---|---|
| `GET` | `/api/v1/recommendations/preferences` | Retrieve authenticated user's current effective preferences (or defaults) | None | `200 OK` | `ApiResponse<RecommendationPreferencesDto>` |
| `PUT` | `/api/v1/recommendations/preferences` | Full replacement/save of recommendation preferences | `RecommendationPreferencesDto` | `200 OK` | `ApiResponse<RecommendationPreferencesDto>` |
| `PATCH` | `/api/v1/recommendations/preferences` | Partial update of recommendation preferences (preserves omitted fields) | `RecommendationPreferencesDto` | `200 OK` | `ApiResponse<RecommendationPreferencesDto>` |
| `DELETE` | `/api/v1/recommendations/preferences` | Reset user preferences to platform defaults (deletes custom DB row) | None | `200 OK` | `ApiResponse<Void>` |
| `GET` | `/api/v1/recommendations/preferences/options` | Retrieve available categories, paces, threshold bounds, and default values | None | `200 OK` | `ApiResponse<Map<String, Object>>` |

---

## 2. API Schemas & Payloads

### 2.1 GET /api/v1/recommendations/preferences
#### Response (200 OK):
```json
{
  "success": true,
  "message": "Operation successful",
  "data": {
    "discoveryPace": "BALANCED",
    "minMatchScoreThreshold": 75,
    "includeRemoteOutsideCountry": true,
    "notifyOnHighConfidenceMatch": false,
    "preferredJobTypes": ["FULL_TIME", "CONTRACT"],
    "preferredLocations": ["San Francisco, CA", "Remote"],
    "enabledCategories": ["JOBS", "SKILLS"],
    "excludedCategories": ["COMPANIES", "PEOPLE", "CAREER_GROWTH", "SIMILAR_JOBS"]
  },
  "timestamp": "2026-10-17T02:00:00.000Z"
}
```

### 2.2 PATCH /api/v1/recommendations/preferences
#### Request:
```json
{
  "minMatchScoreThreshold": 80,
  "notifyOnHighConfidenceMatch": true
}
```
#### Semantics:
Fields omitted from a `PATCH` request (`null`) remain unchanged. `preferredJobTypes`, `preferredLocations`, and category selections from the user's prior configuration are strictly preserved.

### 2.3 GET /api/v1/recommendations/preferences/options
#### Response (200 OK):
```json
{
  "success": true,
  "message": "Operation successful",
  "data": {
    "supportedCategories": ["JOBS", "COMPANIES", "PEOPLE", "SKILLS", "CAREER_GROWTH", "SIMILAR_JOBS"],
    "discoveryPaces": ["EXPLORATORY", "BALANCED", "STRICT"],
    "defaultThreshold": 70,
    "minThreshold": 50,
    "maxThreshold": 95,
    "defaults": {
      "discoveryPace": "BALANCED",
      "minMatchScoreThreshold": 70,
      "includeRemoteOutsideCountry": false,
      "notifyOnHighConfidenceMatch": true,
      "preferredJobTypes": [],
      "preferredLocations": [],
      "enabledCategories": ["JOBS", "COMPANIES", "PEOPLE", "SKILLS", "CAREER_GROWTH", "SIMILAR_JOBS"],
      "excludedCategories": []
    }
  },
  "timestamp": "2026-10-17T02:00:00.000Z"
}
```

---

## 3. Security, Authorization & Isolation Architecture

### 3.1 Principal Identity Derivation
Client-supplied user IDs and tenant IDs are never trusted or accepted in the request URL or body. All operations derive the target user strictly from the authenticated Spring Security `UserPrincipal` context:
```java
@AuthenticationPrincipal UserPrincipal principal
```

### 3.2 Administrative Account Exclusion Policy
In accordance with platform security and data boundary requirements, administrative accounts (`ADMIN`, `SUPER_ADMIN`) are strictly barred from participating in recommendation generation or managing personal candidate recommendation preferences:
```java
securityValidator.assertUserNotAdmin(principal);
```
Violations result in an immediate `AccessDeniedException` (HTTP 403 Forbidden) and security warning audit logs.

### 3.3 Multi-Tenant and Cross-User Isolation
* Personal recommendation preferences belong strictly to individual users. Company roles (`COMPANY_OWNER`, `RECRUITER`, `HIRING_MANAGER`) cannot view or modify the recommendation preferences of another user.
* When querying or updating preferences, the database query filters exclusively on `findByUserId(principal.getId())`.

### 3.4 Input Validation & Sanitization
* Match score thresholds are bounded between `50` and `95` via Jakarta Bean Validation and explicit service checks.
* Category lists are checked against the canonical enum; unsupported category strings throw `IllegalArgumentException` (HTTP 400 Bad Request).
* Discovery pace is checked against allowed constants (`EXPLORATORY`, `BALANCED`, `STRICT`).
