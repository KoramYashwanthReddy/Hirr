# Module 33 — Audit Query and Administration

## 1. Operational Administration Endpoints

Module 33 exposes administrative endpoints designed for enterprise compliance officers, recruiters, and data protection officers (DPO).

---

## 2. API Contract Summary

### 2.1. Audit Trail Querying
- **`GET /api/v1/recruitment/governance/audit/logs`**
  - **Parameters:** `tenantId`, `eventType`, `resourceType`, `actorEmail`, `startDate`, `endDate`, `page`, `size`.
  - **Response:** Paginated `PageResponse<RecruitmentAuditLogDto>`.
  - **Security:** Requires `RECRUITER`, `HIRING_MANAGER`, `ADMIN`, or `SUPER_ADMIN`.

### 2.2. Resource Timeline
- **`GET /api/v1/recruitment/governance/audit/resource/{resourceType}/{resourceId}`**
  - **Parameters:** `tenantId` (optional, default 0).
  - **Response:** List of chronologically ordered audit events relating to the specific resource.

### 2.3. Audit Chain Integrity Verification
- **`GET /api/v1/recruitment/governance/audit/integrity`**
  - **Parameters:** `tenantId`.
  - **Response:** `AuditIntegrityReportDto` (evaluates SHA-256 chain links, head hash, broken count).
  - **Security:** Restricted to `COMPANY_ADMIN`, `ADMIN`, `SUPER_ADMIN`.

### 2.4. Legal Hold Operations
- **`POST /api/v1/recruitment/governance/legal-holds`**: Places active preservation hold.
- **`DELETE /api/v1/recruitment/governance/legal-holds/{holdRef}`**: Releases preservation hold.
- **`GET /api/v1/recruitment/governance/legal-holds`**: Retrieves active legal holds.

### 2.5. Retention Lifecycle Configuration
- **`GET /api/v1/recruitment/governance/retention/policies`**: Returns configured retention durations.
- **`PUT /api/v1/recruitment/governance/retention/policies/{dataCategory}`**: Dynamically updates retention duration and active status.
- **`POST /api/v1/recruitment/governance/retention/execute`**: Executes immediate retention sweep.

