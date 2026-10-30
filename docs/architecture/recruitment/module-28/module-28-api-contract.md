# Module 28: Candidate, Recruiter & Interview Communication Management
## API Contract Specification

### 1. Recruiter Endpoints
Base Paths: `/api/v1/recruitment/communications`, `/api/recruiter/communications`
Authorization: `@PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")`

#### 1.1. Send Communication
- **Method**: `POST /`
- **Request Body**:
  ```json
  {
    "applicationId": 200,
    "candidateId": 2,
    "category": "INTERVIEW_INVITATION",
    "channel": "BOTH",
    "templateKey": "INTERVIEW_INVITATION",
    "templateVariables": {
      "candidateName": "Alice Smith",
      "jobTitle": "Lead Developer",
      "companyName": "Acme Corp",
      "interviewDate": "Nov 4, 2026",
      "interviewTime": "10:00 AM",
      "meetingLink": "https://meet.acme.com/tech-interview"
    },
    "relatedInterviewId": 300,
    "isConfidential": false,
    "idempotencyKey": "req-send-101"
  }
  ```
- **Response**: `200 OK` -> `ApiResponse<RecruitmentCommunicationDto>`

#### 1.2. List Application Communications
- **Method**: `GET /application/{applicationId}`
- **Response**: `200 OK` -> `ApiResponse<List<RecruitmentCommunicationDto>>`

#### 1.3. List Candidate Communications
- **Method**: `GET /candidate/{candidateId}`
- **Response**: `200 OK` -> `ApiResponse<List<RecruitmentCommunicationDto>>`

#### 1.4. Get Communication Details
- **Method**: `GET /{communicationId}`
- **Response**: `200 OK` -> `ApiResponse<RecruitmentCommunicationDto>`

#### 1.5. Resend Communication
- **Method**: `POST /{communicationId}/resend`
- **Response**: `200 OK` -> `ApiResponse<RecruitmentCommunicationDto>`

#### 1.6. Get Delivery Attempts
- **Method**: `GET /{communicationId}/attempts`
- **Response**: `200 OK` -> `ApiResponse<List<RecruitmentCommunicationDeliveryAttemptDto>>`

#### 1.7. Get Templates
- **Method**: `GET /templates?category=INTERVIEW_INVITATION`
- **Response**: `200 OK` -> `ApiResponse<List<RecruitmentCommunicationTemplateDto>>`

#### 1.8. Preview Template
- **Method**: `POST /templates/preview`
- **Request Body**:
  ```json
  {
    "templateKey": "INTERVIEW_INVITATION",
    "variables": {
      "candidateName": "Alice",
      "jobTitle": "Lead Developer",
      "companyName": "Acme Corp"
    }
  }
  ```
- **Response**: `200 OK` -> `ApiResponse<TemplatePreviewResponse>`

---

### 2. Candidate Endpoints
Base Paths: `/api/v1/candidate/communications`, `/api/candidate/communications`
Authorization: `@PreAuthorize("isAuthenticated()")`

#### 2.1. Get My Communications
- **Method**: `GET /my`
- **Description**: Returns all incoming and outgoing recruitment messages for the authenticated candidate.
- **Response**: `200 OK` -> `ApiResponse<List<RecruitmentCommunicationDto>>`

#### 2.2. Mark Communication as Read
- **Method**: `POST /{communicationId}/read`
- **Description**: Sets `readAt = now()`. Verifies candidate ownership to prevent unauthorized access.
- **Response**: `200 OK` -> `ApiResponse<RecruitmentCommunicationDto>`

#### 2.3. Reply to Recruiter Communication
- **Method**: `POST /{communicationId}/reply`
- **Request Body**:
  ```json
  {
    "message": "Thank you for the invitation. I confirm my availability for Friday 10 AM."
  }
  ```
- **Response**: `200 OK` -> `ApiResponse<RecruitmentCommunicationDto>`

