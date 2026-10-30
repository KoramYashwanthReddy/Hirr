# Module 54: REST API Specification

## Base URL
`/api/v1/recruiter`

All endpoints require JWT Bearer authentication and an authorized recruiter role (`COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `ADMIN`, or `SUPER_ADMIN`).

---

## 1. Talent Pools API

### 1.1 Create Talent Pool
- **Method:** `POST`
- **Path:** `/api/v1/recruiter/talent-pools?companyId={companyId}`
- **Request Body:**
  ```json
  {
    "name": "Senior Cloud Infrastructure",
    "description": "Distributed systems, Kubernetes, and cloud networking specialists",
    "category": "ENGINEERING",
    "sharingScope": "TEAM"
  }
  ```
- **Response:** `201 Created`
  ```json
  {
    "success": true,
    "message": "Talent pool created successfully",
    "data": {
      "id": 1,
      "companyId": 100,
      "name": "Senior Cloud Infrastructure",
      "description": "Distributed systems, Kubernetes, and cloud networking specialists",
      "category": "ENGINEERING",
      "sharingScope": "TEAM",
      "status": "ACTIVE",
      "memberCount": 0,
      "createdByUserId": 1,
      "createdByName": "Alex Recruiter",
      "createdAt": "2026-10-30T01:00:00",
      "updatedAt": "2026-10-30T01:00:00"
    }
  }
  ```

### 1.2 List Talent Pools
- **Method:** `GET`
- **Path:** `/api/v1/recruiter/talent-pools?companyId={companyId}`
- **Response:** `200 OK`
  ```json
  {
    "success": true,
    "data": [ ... ]
  }
  ```

### 1.3 Get Talent Pool Detail
- **Method:** `GET`
- **Path:** `/api/v1/recruiter/talent-pools/{poolId}?companyId={companyId}`
- **Response:** `200 OK`
  ```json
  {
    "success": true,
    "data": {
      "pool": { ... },
      "members": [ ... ],
      "recentActivity": [ ... ]
    }
  }
  ```

### 1.4 Update Talent Pool
- **Method:** `PUT`
- **Path:** `/api/v1/recruiter/talent-pools/{poolId}?companyId={companyId}`
- **Request Body:** `TalentPoolUpdateRequest`
- **Response:** `200 OK`

### 1.5 Archive Talent Pool
- **Method:** `DELETE`
- **Path:** `/api/v1/recruiter/talent-pools/{poolId}?companyId={companyId}`
- **Response:** `200 OK`

---

## 2. Pool Membership API

### 2.1 Add Member to Pool
- **Method:** `POST`
- **Path:** `/api/v1/recruiter/talent-pools/{poolId}/members?companyId={companyId}`
- **Request Body:**
  ```json
  {
    "candidateUserId": 245,
    "inclusionReason": "Final round silver-medalist for staff engineer",
    "tags": ["silver-medalist", "distributed-systems"],
    "source": "REDISCOVERY"
  }
  ```
- **Response:** `201 Created`

### 2.2 Remove Member from Pool
- **Method:** `DELETE`
- **Path:** `/api/v1/recruiter/talent-pools/{poolId}/members/{candidateUserId}?companyId={companyId}`
- **Response:** `200 OK`

### 2.3 List Pool Members
- **Method:** `GET`
- **Path:** `/api/v1/recruiter/talent-pools/{poolId}/members?companyId={companyId}`
- **Response:** `200 OK`

---

## 3. Member Tags API

### 3.1 Add Tag to Member
- **Method:** `POST`
- **Path:** `/api/v1/recruiter/talent-pools/{poolId}/members/{memberId}/tags?companyId={companyId}&tag={tag}`
- **Response:** `200 OK`

### 3.2 Remove Tag from Member
- **Method:** `DELETE`
- **Path:** `/api/v1/recruiter/talent-pools/{poolId}/members/{memberId}/tags?companyId={companyId}&tag={tag}`
- **Response:** `200 OK`

---

## 4. Recruiter Notes API

### 4.1 Add Note
- **Method:** `POST`
- **Path:** `/api/v1/recruiter/talent-pools/candidates/{candidateUserId}/notes?companyId={companyId}`
- **Request Body:**
  ```json
  {
    "noteContent": "Strong algorithmic performance; target for Q1 hiring window",
    "visibility": "TEAM",
    "poolId": 1
  }
  ```
- **Response:** `201 Created`

### 4.2 List Notes
- **Method:** `GET`
- **Path:** `/api/v1/recruiter/talent-pools/candidates/{candidateUserId}/notes?companyId={companyId}`
- **Response:** `200 OK`

### 4.3 Delete Note
- **Method:** `DELETE`
- **Path:** `/api/v1/recruiter/talent-pools/notes/{noteId}?companyId={companyId}`
- **Response:** `200 OK`

---

## 5. Saved Candidate Cohorts API

### 5.1 Create Cohort
- **Method:** `POST`
- **Path:** `/api/v1/recruiter/cohorts?companyId={companyId}`
- **Request Body:**
  ```json
  {
    "cohortName": "Q4 Staff Java Candidates",
    "cohortType": "DYNAMIC",
    "description": "Auto-rediscover past applicants and signals with Java experience",
    "criteria": {
      "keywords": "Staff",
      "skills": ["Java", "Spring Boot"],
      "minYearsExperience": 8
    },
    "sharingScope": "TEAM"
  }
  ```
- **Response:** `201 Created`

### 5.2 List Cohorts
- **Method:** `GET`
- **Path:** `/api/v1/recruiter/cohorts?companyId={companyId}`
- **Response:** `200 OK`

### 5.3 Execute Cohort
- **Method:** `POST`
- **Path:** `/api/v1/recruiter/cohorts/{cohortId}/execute?companyId={companyId}`
- **Response:** `200 OK`

---

## 6. Candidate Rediscovery Search API

### 6.1 Rediscover Candidates
- **Method:** `POST`
- **Path:** `/api/v1/recruiter/rediscovery/search?companyId={companyId}`
- **Request Body:**
  ```json
  {
    "keywords": "Distributed Systems",
    "skills": ["Java", "Kubernetes"],
    "location": "Bengaluru",
    "pastApplicationStatus": "REJECTED",
    "page": 0,
    "size": 20
  }
  ```
- **Response:** `200 OK`

