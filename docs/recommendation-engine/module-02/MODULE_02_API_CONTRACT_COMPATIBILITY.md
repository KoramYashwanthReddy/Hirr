# HIRRAPP — RECOMMENDATION ENGINE
## MODULE 02: RECOMMENDATION DOMAIN MODELS, DTOs & SHARED CONTRACTS
### DOCUMENT 03: API CONTRACT COMPATIBILITY & INTEGRATION SPECIFICATION

---

## 1. Overview

This document specifies how Module 02 contracts integrate seamlessly with HirrApp's existing REST API conventions, shared envelopes, pagination models, and frontend client architectures without breaking changes.

---

## 2. API Response Conventions & Envelopes

### A. Reuse of Established Standard: `ApiResponse<T>`

HirrApp uses a global response wrapper located at `com.hyrrapp.common.dto.ApiResponse<T>`.
Module 02 strictly reuses this envelope rather than creating redundant wrappers:

```json
{
  "success": true,
  "message": "Recommendations retrieved successfully",
  "data": { ... },
  "timestamp": "2026-10-17T00:44:44.123"
}
```

### B. Standard Pagination Envelope: `PageResponse<T>`

Paginated recommendation feeds wrap collection results in `PageResponse<T>`:

```json
{
  "content": [
    {
      "id": "b48c66e7-df90-4e0e-a6a9-839f99bc7b99",
      "category": "JOBS",
      "targetId": 101,
      "jobId": 101,
      "title": "Staff Platform Engineer",
      "companyName": "Acme Cloud",
      "matchScore": 94,
      "explanation": "Direct match for Kubernetes and Go",
      "matchHighlights": ["Matches 4 required skills", "Preferred work mode: Remote"],
      "workMode": "REMOTE",
      "employmentType": "FULL_TIME",
      "salaryRange": "$175,000 - $215,000",
      "openingsCount": 2,
      "recommendedAt": "2026-10-17T00:30:00"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 84,
  "totalPages": 5,
  "last": false
}
```

---

## 3. HTTP Status Codes & Error Semantics

| Status Code | Scenario | Handling Mechanism |
| :--- | :--- | :--- |
| `200 OK` | Successful recommendation retrieval or feedback submission | Standard JSON response payload |
| `400 Bad Request` | Invalid pagination size, negative page, illegal sort field, or invalid enum value | Handled by `@ControllerAdvice` returning structured field validation errors |
| `401 Unauthorized` | Missing, expired, or invalid JWT authentication token | Handled by `JwtAuthenticationEntryPoint` |
| `403 Forbidden` | Authenticated user lacks permission (e.g., job seeker requesting candidate recommendations, or admin accessing recommendation feeds) | Handled by `AccessDeniedHandler` |
| `404 Not Found` | Target entity (e.g., requisition ID in candidate request) does not exist | `ResourceNotFoundException` |
| `409 Conflict` | Conflicting state (e.g., duplicate application submission) | `ConflictException` |

---

## 4. Frontend Integration Compatibility

Module 02 maintains 100% backward compatibility with existing Vanilla JS clients:

### A. Existing Network Discovery (`network.api.js` & `network-discovery.js`)
- Existing endpoints `GET /api/v1/network/discovery/people` and `GET /api/v1/network/discovery/companies` remain completely intact.
- Verified via `NetworkDiscoveryServiceTest` (4/4 tests pass) and `network-discovery-recommendations.test.mjs` (5/5 tests pass).
- In Phase 2 (Module 11 & Module 10), these endpoints will seamlessly adopt `PeopleRecommendationDto` and `CompanyRecommendationDto`.

### B. Job Search and Recommendations (`jobs.js`)
- Future recommendation feeds will be consumed by `jobs.js` utilizing the fields defined in `JobRecommendationDto` (`matchScore`, `matchHighlights`, `explanation`, `workMode`).

### C. Recruiter Candidate Discovery (`candidates.api.js`)
- Recruiter workspaces consuming candidate recommendations will receive `CandidateRecommendationDto`, guaranteeing that candidate contact data is shielded and only authorized candidates are presented.
