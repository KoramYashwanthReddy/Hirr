# Module 50 API Contracts & Specification

## 1. Overview
All endpoints require authentication via JWT bearer tokens and are secured under the candidate role (`@PreAuthorize("isAuthenticated()")`).

---

## 2. Career Passport Endpoints

### 2.1 Get Career Passport Summary
- **Route**: `GET /api/v1/candidates/passport/me`
- **Response**: `200 OK`
```json
{
  "success": true,
  "message": "Career Passport retrieved successfully",
  "data": {
    "userId": 101,
    "candidateId": 501,
    "profile": {
      "fullName": "Jane Doe",
      "headline": "Senior Cloud Architect",
      "currentJobTitle": "Staff Software Engineer",
      "totalYearsOfExperience": 10,
      "email": "jane.doe@example.com",
      "phone": "+1-555-0199",
      "city": "San Francisco",
      "country": "USA"
    },
    "completeness": {
      "totalPercentage": 85,
      "foundationCompleted": true,
      "missingSections": []
    },
    "totalResumes": 2,
    "totalCoverLetters": 3,
    "totalReusableAnswers": 5,
    "hasDefaultResume": true,
    "hasDefaultCoverLetter": true,
    "visibility": "PRIVATE",
    "lastUpdated": "2026-10-29T22:30:00"
  }
}
```

---

### 2.2 Export Career Passport (Data Portability)
- **Route**: `GET /api/v1/candidates/passport/export`
- **Response**: `200 OK`
```json
{
  "success": true,
  "message": "Career Passport exported successfully",
  "data": {
    "userId": 101,
    "exportTimestamp": "2026-10-29T22:35:00",
    "exportSchemaVersion": "1.0.0",
    "platform": "HyrrApp Enterprise Recruitment",
    "profile": { ... },
    "resumes": [ ... ],
    "coverLetters": [ ... ],
    "reusableAnswers": [ ... ],
    "submittedApplications": [ ... ],
    "privacySettings": { ... }
  }
}
```

---

## 3. Cover Letter Kit Endpoints

### 3.1 List Cover Letters
- **Route**: `GET /api/v1/candidates/passport/cover-letters`
- **Response**: `200 OK` (`List<CandidateCoverLetterDto>`)

### 3.2 Create Cover Letter
- **Route**: `POST /api/v1/candidates/passport/cover-letters`
- **Payload**:
```json
{
  "title": "Backend Engineering Pitch",
  "content": "Dear Hiring Team, I specialize in building distributed Java systems...",
  "isDefault": true
}
```
- **Response**: `201 Created`

### 3.3 Update Cover Letter
- **Route**: `PUT /api/v1/candidates/passport/cover-letters/{id}`
- **Payload**: same as Create
- **Response**: `200 OK`

### 3.4 Set Default Cover Letter
- **Route**: `PUT /api/v1/candidates/passport/cover-letters/{id}/default`
- **Response**: `200 OK`

### 3.5 Delete Cover Letter
- **Route**: `DELETE /api/v1/candidates/passport/cover-letters/{id}`
- **Response**: `200 OK`

---

## 4. Reusable Answers Endpoints

### 4.1 List Reusable Answers
- **Route**: `GET /api/v1/candidates/passport/reusable-answers`
- **Response**: `200 OK` (`List<CandidateReusableAnswerDto>`)

### 4.2 Save / Update Reusable Answer
- **Route**: `POST /api/v1/candidates/passport/reusable-answers`
- **Payload**:
```json
{
  "questionKey": "work_authorization",
  "questionLabel": "Are you authorized to work in the US?",
  "category": "ELIGIBILITY",
  "answerText": "Yes, authorized without sponsorship requirement."
}
```
- **Response**: `200 OK`

### 4.3 Delete Reusable Answer
- **Route**: `DELETE /api/v1/candidates/passport/reusable-answers/{id}`
- **Response**: `200 OK`

---

## 5. Application Prefill Kit Endpoint

### 5.1 Generate Prefill Kit for Job
- **Route**: `GET /api/v1/candidates/kit/prefill?jobId={jobId}`
- **Response**: `200 OK`
```json
{
  "success": true,
  "message": "Application prefill kit generated successfully",
  "data": {
    "jobId": 201,
    "jobTitle": "Lead Backend Platform Engineer",
    "companyName": "Acme Corp",
    "selectedResumeId": 1,
    "selectedCoverLetterId": 10,
    "selectedCoverLetterContent": "Dear Hiring Team...",
    "prefilledAnswers": {
      "fullName": "Jane Doe",
      "email": "jane.doe@example.com",
      "phone": "+1-555-0199",
      "work_authorization": "Yes, authorized without sponsorship requirement."
    },
    "missingRequiredFields": [],
    "consentDisclosure": "By submitting this application, you authorize Acme Corp to view your selected resume...",
    "eligibleToApply": true
  }
}
```

