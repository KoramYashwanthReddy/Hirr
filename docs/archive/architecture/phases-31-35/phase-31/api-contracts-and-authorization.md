# Module 31 — API Contracts and Authorization

## 1. Overview

Module 31 provides stable RESTful API contracts following HirrApp's microservice API design conventions. All requests are authenticated via Spring Security and JWT, with fine-grained role-based access control (RBAC), multi-tenant scoping, and input validation.

---

## 2. Candidate Recommendation Endpoints (`CandidateNextActionController`)

Base Path: `/api/v1/recommendations/candidate`

### 2.1 Get Candidate Next Actions
- **Method & Path**: `GET /api/v1/recommendations/candidate/next-actions`
- **Security**: `@PreAuthorize("isAuthenticated()")`
- **Permitted Roles**: `ROLE_USER` (Job Seekers). Administrative roles (`ROLE_ADMIN`, `ROLE_SUPER_ADMIN`) are explicitly barred.
- **Response**: `200 OK`
  ```json
  {
    "success": true,
    "message": "Candidate next actions retrieved successfully",
    "data": [
      {
        "actionId": "ACT-OFFER-501",
        "actionType": "RESPOND_TO_OFFER",
        "title": "Respond to Formal Offer",
        "description": "Review compensation package (USD 140000.00) and accept or decline.",
        "priority": "URGENT",
        "actionUrl": "/app/user/offers/501",
        "entityId": 501,
        "entityType": "JOB_OFFER",
        "deadline": "2026-11-05T18:00:00",
        "reason": "Pending offer requires explicit candidate acceptance before expiration.",
        "generatedAt": "2026-10-31T17:15:00Z"
      }
    ]
  }
  ```

### 2.2 Get Candidate Career Insights
- **Method & Path**: `GET /api/v1/recommendations/candidate/insights`
- **Security**: `@PreAuthorize("isAuthenticated()")`
- **Permitted Roles**: `ROLE_USER`
- **Response**: `200 OK`
  ```json
  {
    "success": true,
    "message": "Candidate career insights retrieved successfully",
    "data": [
      {
        "insightId": "INSIGHT-PROFILE-101",
        "insightType": "PROFILE_COMPLETENESS",
        "title": "Complete Your Professional Profile",
        "explanation": "Profiles with complete headlines, location, and summaries receive up to 3x more recruiter views.",
        "suggestedAction": "Update missing profile sections: Headline, City",
        "actionUrl": "/app/user/profile",
        "supportingData": {
          "missingFields": ["Headline", "City"],
          "completenessScore": 60
        },
        "createdAt": "2026-10-31T17:15:00Z",
        "expiresAt": "2026-11-07T17:15:00Z"
      }
    ]
  }
  ```

### 2.3 Get Application Next Steps
- **Method & Path**: `GET /api/v1/recommendations/candidate/applications/next-steps`
- **Security**: `@PreAuthorize("isAuthenticated()")`
- **Permitted Roles**: `ROLE_USER`
- **Response**: `200 OK`
  ```json
  {
    "success": true,
    "message": "Application next steps retrieved successfully",
    "data": [
      {
        "applicationId": 401,
        "jobId": 701,
        "jobTitle": "Staff Software Engineer",
        "companyName": "TechCorp",
        "applicationStatus": "INTERVIEW",
        "currentStageName": "Technical Screening",
        "suggestedAction": "Action Required: Review interview confirmation and round requirements.",
        "priority": "HIGH",
        "guidanceNotes": "Scheduled interview at 2026-11-02T14:00:00",
        "interviewScheduledAt": "2026-11-02T14:00:00",
        "offerExpiresAt": null,
        "lastStatusUpdate": "2026-10-30T10:00:00",
        "actionUrl": "/app/user/applications/401"
      }
    ]
  }
  ```

### 2.4 Evaluate Relevance Score (Ad-Hoc / Match Check)
- **Method & Path**: `POST /api/v1/recommendations/candidate/match/evaluate`
- **Security**: `@PreAuthorize("isAuthenticated()")`
- **Request Body**:
  ```json
  {
    "jobId": 701,
    "candidateId": 101,
    "candidateSkills": ["Java", "Spring Boot", "Docker", "PostgreSQL"],
    "candidateExperienceYears": 5.0,
    "candidateLocation": "Bangalore",
    "candidateWorkModePreference": "REMOTE",
    "candidateEmploymentTypePreference": "FULL_TIME"
  }
  ```
- **Response**: `200 OK` with `DeterministicRelevanceScoreDto`.

---

## 3. Recruiter Recommendation Endpoints

Recruiter recommendation operations reuse canonical controllers enriched with Module 30 subscription gates:

| Method & Path | Controller | Purpose | Required Roles | Tenant Scoping Rule |
| :--- | :--- | :--- | :--- | :--- |
| `GET /api/v1/recommendations/hiring-actions` | `HiringActionRecommendationController` | Recruiter next-best actions | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER` | Scoped to caller's active company membership |
| `GET /api/v1/recommendations/candidates` | `CandidateDiscoveryController` | Candidate discovery & talent match | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER` | Requires `ADVANCED_SCREENING` plan entitlement |
| `POST /api/v1/recommendations/feedback` | `RecommendationFeedbackController` | Capture user feedback (click, dismiss, save) | Authenticated | Scoped to caller's user ID |

---

## 4. Authorization & Security Invariants

1. **Anti-IDOR Protection**: When evaluating relevance scores or retrieving candidate actions, non-recruiter users can only query their own `candidateId`. Attempting to query another candidate's private score returns `403 Forbidden`.
2. **Tenant Scoping**: All recruiter endpoints resolve company context via `CompanyMemberRepository` (`ACTIVE` status). Attempting to query cross-tenant actions or requisitions returns `403 Forbidden`.
3. **No Blind Trust**: Client-supplied tenant IDs, candidate IDs, or scores are never trusted without server-side validation against verified database entities.

