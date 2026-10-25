# COMPANY & WORKSPACE SERVICE API CONTRACTS

**Service Port:** 8086  
**Protocol:** HTTP/1.1 REST  
**Data Format:** `application/json`  

---

## 1. Client-Facing Endpoints (Public & Authenticated)

### 1.1 Company Management

#### `POST /api/company` & `POST /api/v1/company`
Creates a new company and automatically provisions a Default Workspace. The authenticated creator is designated as `COMPANY_OWNER`.

- **Headers:** `Authorization: Bearer <jwt>`
- **Request Body:**
  ```json
  {
    "name": "Acme Global",
    "domain": "acme.com",
    "website": "https://acme.com",
    "description": "Enterprise cloud talent solutions",
    "industry": "Software",
    "companySize": "500-1000",
    "headquarters": "San Francisco, CA"
  }
  ```
- **Response (201 Created):**
  ```json
  {
    "success": true,
    "message": "Company created successfully",
    "data": {
      "id": 1,
      "name": "Acme Global",
      "slug": "acme-global",
      "domain": "acme.com",
      "website": "https://acme.com",
      "logoUrl": null,
      "description": "Enterprise cloud talent solutions",
      "industry": "Software",
      "companySize": "500-1000",
      "headquarters": "San Francisco, CA",
      "status": "ACTIVE",
      "verificationStatus": "UNVERIFIED",
      "createdAt": "2026-10-24T18:00:00Z"
    }
  }
  ```
- **Error Responses:**
  - `400 Bad Request`: Validation failure (empty name, invalid domain).
  - `409 Conflict`: Company with domain already exists.

#### `GET /api/company/{id}` & `GET /api/v1/company/{id}`
Retrieves company details. Caller must be an active member of the company.

- **Headers:** `Authorization: Bearer <jwt>`
- **Response (200 OK):** `CompanyResponse` DTO.
- **Error Responses:**
  - `403 Forbidden`: Caller is not a member of this company.
  - `404 Not Found`: Company not found.

#### `PUT /api/company/{id}` & `PUT /api/v1/company/{id}`
Updates company profile. Caller must have `COMPANY_OWNER` or `COMPANY_ADMIN` role.

- **Headers:** `Authorization: Bearer <jwt>`
- **Request Body:** `UpdateCompanyProfileRequest`
- **Response (200 OK):** Updated `CompanyResponse` DTO.
- **Error Responses:**
  - `403 Forbidden`: Caller has insufficient permissions (e.g. `RECRUITER`).

#### `POST /api/company/{id}/transfer-ownership`
Transfers company ownership to another member. Caller must be the current `COMPANY_OWNER`.

- **Headers:** `Authorization: Bearer <jwt>`
- **Request Body:**
  ```json
  {
    "newOwnerUserId": 1002
  }
  ```
- **Response (200 OK):**
  ```json
  {
    "success": true,
    "message": "Ownership transferred successfully"
  }
  ```
- **Error Responses:**
  - `403 Forbidden`: Caller is not `COMPANY_OWNER`.
  - `404 Not Found`: Target user is not an active member of the company.

---

### 1.2 Membership & Invitations

#### `GET /api/company/{id}/members` & `GET /api/v1/company/{id}/members`
Lists all members in the company. Caller must be an active member.

- **Headers:** `Authorization: Bearer <jwt>`
- **Response (200 OK):**
  ```json
  {
    "success": true,
    "data": [
      {
        "id": 1,
        "companyId": 1,
        "userId": 1001,
        "role": "COMPANY_OWNER",
        "status": "ACTIVE",
        "joinedAt": "2026-10-24T18:00:00Z"
      }
    ]
  }
  ```

#### `POST /api/company/{id}/invitations`
Invites a user to the company with a designated role. Caller must be `COMPANY_OWNER` or `COMPANY_ADMIN`.

- **Headers:** `Authorization: Bearer <jwt>`
- **Request Body:**
  ```json
  {
    "email": "sarah@acme.com",
    "role": "RECRUITER"
  }
  ```
- **Response (201 Created):**
  ```json
  {
    "success": true,
    "message": "Invitation sent successfully",
    "data": {
      "id": 1,
      "companyId": 1,
      "email": "sarah@acme.com",
      "role": "RECRUITER",
      "status": "PENDING",
      "rawToken": "b8f4c2... (provided in response for notification dispatch)",
      "expiresAt": "2026-10-31T18:00:00Z"
    }
  }
  ```

#### `POST /api/company/invitations/accept`
Accepts an invitation using the raw token.

- **Headers:** `Authorization: Bearer <jwt>`
- **Request Body:**
  ```json
  {
    "rawToken": "b8f4c2..."
  }
  ```
- **Response (200 OK):** `CompanyMemberResponse`

---

### 1.3 Workspace Management

#### `POST /api/v1/workspaces` & `POST /api/workspaces`
Creates a new workspace within a company. Caller must be `COMPANY_OWNER` or `COMPANY_ADMIN`.

- **Headers:** `Authorization: Bearer <jwt>`
- **Request Body:**
  ```json
  {
    "companyId": 1,
    "name": "Engineering Hiring",
    "description": "Technical and engineering recruitment workspace"
  }
  ```
- **Response (201 Created):** `WorkspaceResponse`

#### `GET /api/v1/workspaces/{id}`
Retrieves workspace details. Caller must be an active company member.

- **Headers:** `Authorization: Bearer <jwt>`
- **Response (200 OK):** `WorkspaceResponse`

#### `GET /api/v1/workspaces/company/{companyId}`
Lists all active workspaces for a company.

- **Headers:** `Authorization: Bearer <jwt>`
- **Response (200 OK):** List of `WorkspaceResponse`

#### `POST /api/v1/workspaces/{id}/members`
Assigns a company member to a workspace with a `WorkspaceRole`.

- **Headers:** `Authorization: Bearer <jwt>`
- **Request Body:**
  ```json
  {
    "userId": 1002,
    "role": "RECRUITER"
  }
  ```
- **Response (201 Created):** `WorkspaceMemberResponse`

---

## 2. Internal Service-to-Service Endpoints

These endpoints are strictly for internal microservice calls. Direct client access is rejected by Gateway security.

- **Security Requirements:**
  - Header `X-Internal-Service-Key: <configured_internal_secret>`
  - Header `X-Caller-Service: <allowlisted_service>`

### 2.1 Company Validation
#### `GET /internal/v1/company/{companyId}/validate`
Used by Job Service, Billing Service, and Application Service to verify company existence and active state.

- **Response (200 OK):**
  ```json
  {
    "success": true,
    "data": {
      "companyId": 1,
      "name": "Acme Global",
      "status": "ACTIVE",
      "valid": true
    }
  }
  ```

### 2.2 Workspace Validation
#### `GET /internal/v1/company/{companyId}/workspaces/{workspaceId}/validate`
Used by Job Service when creating a job posting to ensure the workspace belongs to the specified company and is active.

- **Response (200 OK):**
  ```json
  {
    "success": true,
    "data": {
      "companyId": 1,
      "workspaceId": 1,
      "name": "Default Workspace",
      "status": "ACTIVE",
      "valid": true
    }
  }
  ```

### 2.3 Member Role Verification
#### `GET /internal/v1/company/{companyId}/members/{userId}/role`
Used by downstream services to verify if a user has recruiter/admin authority in the company.

- **Response (200 OK):**
  ```json
  {
    "success": true,
    "data": {
      "companyId": 1,
      "userId": 1001,
      "role": "COMPANY_OWNER",
      "active": true
    }
  }
  ```
