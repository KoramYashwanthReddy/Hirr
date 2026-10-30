# HirrApp Recruitment Architecture — Module 12
## Candidate Profile & Recruitment Records API Contract Specification

### 1. Overview & Base Route
All candidate-managed operations are governed under the versioned base path `/api/v1/candidates`.

Authentication: `Authorization: Bearer <JWT>` containing valid `UserPrincipal`.

---

### 2. Canonical API Endpoints Catalog

#### 2.1 Profile Lifecycle Endpoints
| HTTP Method | Route | Description | Auth Requirement | Response DTO |
|---|---|---|---|---|
| `GET` | `/api/v1/candidates/me/profile` | Retrieve the authenticated candidate's full profile (including private contact & resumes) | Authenticated Candidate | `ApiResponse<CandidateProfileDto>` |
| `POST` | `/api/v1/candidates/me/profile/initialize` | Idempotently create default profile & preferences if missing | Authenticated Candidate | `ApiResponse<CandidateProfileDto>` |
| `PUT` | `/api/v1/candidates/me/profile` | Update permitted candidate profile fields (headline, summary, location, preferences) | Authenticated Candidate | `ApiResponse<CandidateProfileDto>` |
| `GET` | `/api/v1/candidates/{candidateId}/profile` | View another candidate's profile (subject to privacy & redaction rules) | Authenticated User | `ApiResponse<CandidateProfileDto>` |
| `GET` | `/api/v1/candidates/me/completeness` | Retrieve calculated profile completeness score and breakdown | Authenticated Candidate | `ApiResponse<ProfileCompletionResponse>` |
| `PUT` | `/api/v1/candidates/me/visibility` | Quick-update candidate visibility mode (`PUBLIC`, `AUTHENTICATED`, `PRIVATE`) | Authenticated Candidate | `ApiResponse<CandidateProfileDto>` |

#### 2.2 Privacy & Contact Controls Endpoints
| HTTP Method | Route | Description | Auth Requirement | Response DTO |
|---|---|---|---|---|
| `GET` | `/api/v1/candidates/me/privacy` | Retrieve candidate privacy settings & discovery flags | Authenticated Candidate | `ApiResponse<CandidatePrivacySettingsDto>` |
| `PUT` | `/api/v1/candidates/me/privacy` | Update privacy settings (`visibilityMode`, `showEmail`, `showPhone`, `showResumes`, `allowRecruiterDiscovery`, `shareUpdates`) | Authenticated Candidate | `ApiResponse<CandidatePrivacySettingsDto>` |

#### 2.3 Recruitment Record Relationships (REC-008 Milestone Endpoints)
| HTTP Method | Route | Description | Auth Requirement | Response DTO |
|---|---|---|---|---|
| `GET` | `/api/v1/candidates/me/applications` | List candidate's submitted applications with sanitized public milestone stages | Authenticated Candidate | `ApiResponse<List<CandidateApplicationSummaryDto>>` |
| `GET` | `/api/v1/candidates/me/applications/{applicationId}` | Retrieve sanitized application details for a specific submission owned by candidate | Authenticated Candidate | `ApiResponse<CandidateApplicationSummaryDto>` |

#### 2.4 Profile Sub-Resource Endpoints (Skills, Employment, Education, Certs, Projects)
- `GET`, `POST`, `PUT /me/skills/{id}`, `DELETE /me/skills/{id}`
- `GET`, `POST`, `PUT /me/employment/{id}`, `DELETE /me/employment/{id}`
- `GET`, `POST`, `PUT /me/education/{id}`, `DELETE /me/education/{id}`
- `GET`, `POST`, `PUT /me/certifications/{id}`, `DELETE /me/certifications/{id}`
- `GET`, `POST`, `PUT /me/projects/{id}`, `DELETE /me/projects/{id}`

---

### 3. Request and Response Schemas

#### 3.1 CandidateApplicationSummaryDto
```json
{
  "applicationId": 7001,
  "jobId": 55,
  "jobTitle": "Lead Platform Engineer",
  "companyId": 10,
  "companyName": "Starlight Tech",
  "location": "Remote",
  "employmentType": "FULL_TIME",
  "appliedDate": "2026-10-15",
  "status": "INTERVIEW",
  "milestoneStage": "Interview Stage",
  "hasUpcomingInterview": true,
  "upcomingInterviewScheduledAt": "2026-10-31T14:00:00",
  "upcomingInterviewType": "VIDEO",
  "offerExtended": false,
  "offerStatus": null,
  "isWithdrawn": false,
  "withdrawnAt": null,
  "createdAt": "2026-10-15T09:30:00",
  "updatedAt": "2026-10-29T10:15:00"
}
```

#### 3.2 CandidatePrivacySettingsDto
```json
{
  "candidateId": 101,
  "visibilityMode": "AUTHENTICATED",
  "showEmail": false,
  "showPhone": false,
  "showResumes": false,
  "allowRecruiterDiscovery": true,
  "shareUpdates": true,
  "updatedAt": "2026-10-29T01:30:00"
}
```

---

### 4. Milestone Stage Mapping & Redaction Invariant (REC-008)
Candidates receive clear milestone transparency, but all internal deliberative records are stripped:

| Internal Application Status | Candidate-Facing Milestone Stage | Internal Data Stripped from Candidate View |
|---|---|---|
| `APPLIED` | "Application Submitted" | Recruiter assignments, source attribution |
| `SCREENING` | "In Screening Review" | Screening scores, reviewer rubric notes, knockout flags |
| `SHORTLISTED` | "Shortlisted" | Internal rank, reviewer recommendations |
| `INTERVIEW` | "Interview Stage" | Scorecard marks, interviewer comments, interview notes |
| `OFFER` | "Offer Extended" (only when formally extended) | Draft compensation proposals, internal margin calculations, approval history |
| `HIRED` | "Hired" | Internal salary bands, commission notes |
| `WITHDRAWN` | "Application Withdrawn" | Internal recruiter withdrawal notes |
| `REJECTED` | "Application Concluded" | Detailed internal rejection reason codes, competitor flags |

