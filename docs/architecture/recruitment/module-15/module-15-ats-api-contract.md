# Module 15 — ATS API Contract Specification

## 1. Overview

This document specifies the REST API contracts exposed by the Recruiter Applicant Tracking System (ATS) under `/api/recruiter/applications` and `/api/v1/recruiter/applications`.

All endpoints require JWT Bearer authentication and role authorization:
`hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')`.

---

## 2. API Endpoints

### 2.1 Search & List Applications
- **Route**: `GET /api/recruiter/applications`
- **Query Parameters**:
  - `search` (string, optional): Keyword matching candidate name, candidate email, job title, or application ID (`HIR-XXXX`).
  - `jobId` (long, optional): Filter by job posting ID.
  - `status` (string, optional): Canonical status (`APPLIED`, `SCREENING`, `SHORTLISTED`, `INTERVIEW`, `OFFER`, `HIRED`, `REJECTED`, `WITHDRAWN`).
  - `assignedRecruiterId` (long, optional): Filter by assigned recruiter user ID.
  - `unassignedOnly` (boolean, optional): If `true`, returns only unassigned applications.
  - `fromDate`, `toDate` (ISO-8601 Date, optional): Filter by application submission date (`createdAt`).
  - `updatedFromDate`, `updatedToDate` (ISO-8601 Date, optional): Filter by last modified date.
  - `page` (integer, default `0`): Page index (0-based).
  - `size` (integer, default `20`, max `100`): Page size.
  - `sort` (string, default `createdAt,desc`): Sort order (e.g. `createdAt,desc`, `updatedAt,desc`, `status,asc`).
- **Response**: `200 OK`
```json
{
  "success": true,
  "message": "Recruiter applications retrieved successfully",
  "data": {
    "content": [
      {
        "id": 1001,
        "applicantName": "Alice Smith",
        "applicantEmail": "alice@example.com",
        "jobId": 501,
        "jobTitle": "Backend Engineer",
        "status": "APPLIED",
        "stage": "APPLIED",
        "version": 1,
        "assignedRecruiterId": 105,
        "assignedRecruiterName": "John Doe",
        "appliedDate": "2026-10-25",
        "createdAt": "2026-10-25T10:30:00Z"
      }
    ],
    "page": 0,
    "size": 20,
    "totalElements": 1,
    "totalPages": 1
  }
}
```

---

### 2.2 Operational Pipeline Metrics
- **Route**: `GET /api/recruiter/applications/metrics`
- **Query Parameters**:
  - `companyId` (long, optional): Company identifier (defaults to user's company).
  - `jobId` (long, optional): Scopes metrics to a specific job.
- **Response**: `200 OK`
```json
{
  "success": true,
  "message": "ATS pipeline metrics retrieved successfully",
  "data": {
    "totalApplications": 45,
    "activeApplications": 38,
    "terminalApplications": 7,
    "statusDistribution": {
      "APPLIED": 12,
      "SCREENING": 10,
      "SHORTLISTED": 6,
      "INTERVIEW": 7,
      "OFFER": 3,
      "HIRED": 2,
      "REJECTED": 4,
      "WITHDRAWN": 1
    },
    "awaitingReviewCount": 22,
    "shortlistedCount": 6,
    "interviewStageCount": 7,
    "offerStageCount": 3,
    "hiredCount": 2,
    "rejectedCount": 4,
    "withdrawnCount": 1,
    "unassignedCount": 15,
    "overdueCount": 5,
    "recentlySubmittedCount": 8,
    "recruiterDistribution": []
  }
}
```

---

### 2.3 Bulk Status Transition
- **Route**: `POST /api/recruiter/applications/bulk/status`
- **Request Body**:
```json
{
  "applicationIds": [1001, 1002, 1003],
  "targetStatus": "SCREENING",
  "reason": "Bulk moved to initial screening",
  "notes": "Batch review conducted by recruiting team"
}
```
- **Response**: `200 OK` (Partial Success Semantics)
```json
{
  "success": true,
  "message": "Bulk status update completed",
  "data": {
    "totalRequested": 3,
    "successCount": 2,
    "failureCount": 1,
    "results": [
      {
        "applicationId": 1001,
        "success": true,
        "status": "SCREENING"
      },
      {
        "applicationId": 1002,
        "success": true,
        "status": "SCREENING"
      },
      {
        "applicationId": 1003,
        "success": false,
        "errorMessage": "Terminal application in state REJECTED cannot be transitioned"
      }
    ]
  }
}
```

---

### 2.4 Bulk Recruiter Assignment
- **Route**: `POST /api/recruiter/applications/bulk/assign`
- **Request Body**:
```json
{
  "applicationIds": [1001, 1002],
  "recruiterUserId": 105,
  "notes": "Workload balancing"
}
```
- **Response**: `200 OK`
```json
{
  "success": true,
  "message": "Bulk recruiter assignment completed",
  "data": {
    "totalRequested": 2,
    "successCount": 2,
    "failureCount": 0,
    "results": [
      {
        "applicationId": 1001,
        "success": true,
        "assignedRecruiterId": 105
      },
      {
        "applicationId": 1002,
        "success": true,
        "assignedRecruiterId": 105
      }
    ]
  }
}
```

---

### 2.5 Single Recruiter Assignment & Unassignment
- **Route**: `POST /api/recruiter/applications/{id}/assign`
- **Request Body**:
```json
{
  "recruiterUserId": 105,
  "notes": "Assigned lead recruiter"
}
```
- **Route**: `POST /api/recruiter/applications/{id}/unassign?notes=Reassigning`
- **Response**: `200 OK`

