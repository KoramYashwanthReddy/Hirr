# Module 21 — API Contract & Endpoint Specification

## 1. Overview

Module 21 exposes secure, idempotent, tenant-isolated REST APIs under two distinct controller namespaces:
1. `/api/recruitment/interviews/scheduling` — For recruiters, hiring managers, and interviewers managing schedules, conflict checks, and availability.
2. `/api/candidate/interviews` — For candidates viewing their upcoming and past interview schedules with privacy-safe redaction.

---

## 2. Recruiter & ATS Scheduling Endpoints

### 2.1 Schedule an Interview
- **Method**: `POST`
- **Path**: `/api/recruitment/interviews/scheduling/{interviewId}/schedule`
- **Security**: `@PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'ADMIN', 'SUPER_ADMIN')")`
- **Request Body**:
  ```json
  {
    "scheduledAt": "2026-11-20T14:00:00",
    "timezone": "America/New_York",
    "durationMinutes": 60,
    "interviewerIds": [88, 89]
  }
  ```
- **Response**: `200 OK`
  ```json
  {
    "id": 10,
    "applicationId": 501,
    "roundId": 3,
    "roundName": "System Design",
    "status": "SCHEDULED",
    "scheduledAt": "2026-11-20T19:00:00",
    "timezone": "America/New_York",
    "durationMinutes": 60,
    "meetingLink": "https://meet.hyrrapp.com/int-10",
    "location": "Virtual - Room A",
    "instructions": "Be prepared with system diagram tool",
    "createdAt": "2026-11-01T10:00:00",
    "updatedAt": "2026-11-01T10:05:00"
  }
  ```
- **Error Codes**:
  - `400 Bad Request`: `InvalidInterviewStatusTransitionException` or Bean Validation error.
  - `404 Not Found`: Interview not found for current company.
  - `409 Conflict`: `InterviewScheduleConflictException` (Overlapping booking or out of working hours).

---

### 2.2 Reschedule an Interview
- **Method**: `PUT`
- **Path**: `/api/recruitment/interviews/scheduling/{interviewId}/reschedule`
- **Security**: `@PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'ADMIN', 'SUPER_ADMIN')")`
- **Request Body**:
  ```json
  {
    "scheduledAt": "2026-11-22T10:00:00",
    "timezone": "Europe/London",
    "durationMinutes": 45,
    "reason": "Candidate requested postponement due to medical appointment"
  }
  ```
- **Response**: `200 OK` (Updated `InterviewResponse`)
- **Rollback Invariant**: If validation or conflict detection fails, the original schedule remains untouched.

---

### 2.3 Cancel an Interview
- **Method**: `PUT`
- **Path**: `/api/recruitment/interviews/scheduling/{interviewId}/cancel`
- **Security**: `@PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'ADMIN', 'SUPER_ADMIN')")`
- **Request Body**:
  ```json
  {
    "reason": "Position filled by internal transfer"
  }
  ```
- **Response**: `200 OK` (Status set to `CANCELLED`, slot released, audit history recorded).

---

### 2.4 Check Scheduling Conflicts (Pre-Flight)
- **Method**: `POST`
- **Path**: `/api/recruitment/interviews/scheduling/conflict-check`
- **Security**: `@PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER', 'ADMIN', 'SUPER_ADMIN')")`
- **Request Body**:
  ```json
  {
    "interviewId": 10,
    "applicationId": 501,
    "interviewerIds": [88, 89],
    "proposedStartUtc": "2026-11-20T19:00:00",
    "durationMinutes": 60,
    "timezone": "America/New_York",
    "excludeInterviewId": 10
  }
  ```
- **Response**: `200 OK`
  ```json
  {
    "hasConflict": false,
    "message": "No conflicts detected for the proposed time window.",
    "conflicts": []
  }
  ```
  Or when conflicting:
  ```json
  {
    "hasConflict": true,
    "message": "Interviewer John Doe has a conflicting interview from 2026-11-20T18:30:00 to 2026-11-20T19:30:00",
    "conflicts": [
      {
        "conflictType": "INTERVIEWER_OVERLAP",
        "interviewerId": 88,
        "interviewerName": "John Doe",
        "conflictStartUtc": "2026-11-20T18:30:00",
        "conflictEndUtc": "2026-11-20T19:30:00",
        "message": "Interviewer John Doe has a conflicting interview from 2026-11-20T18:30:00 to 2026-11-20T19:30:00"
      }
    ]
  }
  ```

---

### 2.5 Query Interview Details (Localized)
- **Method**: `GET`
- **Path**: `/api/recruitment/interviews/scheduling/{interviewId}?targetTimezone=America/New_York`
- **Security**: `@PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER', 'ADMIN', 'SUPER_ADMIN')")`
- **Response**: `200 OK` (`InterviewScheduleDetailDto` with localized start/end times and panel roster).

---

### 2.6 Find Available Slots
- **Method**: `POST`
- **Path**: `/api/recruitment/interviews/scheduling/available-slots`
- **Request Body**:
  ```json
  {
    "interviewerIds": [88, 89],
    "startDate": "2026-11-20",
    "endDate": "2026-11-24",
    "durationMinutes": 45,
    "stepMinutes": 30,
    "timezone": "America/New_York"
  }
  ```
- **Response**: `200 OK` (Array of candidate slot windows intersecting all panel interviewers).

---

## 3. Candidate-Facing Schedule Endpoints

### 3.1 List My Scheduled Interviews
- **Method**: `GET`
- **Path**: `/api/candidate/interviews?targetTimezone=Asia/Kolkata`
- **Security**: `@PreAuthorize("hasRole('CANDIDATE')")`
- **Response**: `200 OK`
  ```json
  [
    {
      "interviewId": 10,
      "roundName": "Technical System Architecture",
      "jobTitle": "Lead Distributed Systems Engineer",
      "companyName": "Acme Technologies",
      "status": "SCHEDULED",
      "startUtc": "2026-11-20T19:00:00",
      "endUtc": "2026-11-20T20:00:00",
      "localStart": "2026-11-21T00:30:00",
      "localEnd": "2026-11-21T01:30:00",
      "formattedLocalTime": "2026-11-21 00:30 Asia/Kolkata",
      "timezone": "Asia/Kolkata",
      "durationMinutes": 60,
      "meetingLink": "https://meet.hyrrapp.com/int-10",
      "instructions": "Please ensure you have a camera and whiteboard enabled"
    }
  ]
  ```

### 3.2 Candidate Privacy Protections
- Recruiter internal notes, candidate screening scores, interviewer evaluation rubrics, and interviewer internal email addresses are strictly stripped from the DTO returned to candidates.

