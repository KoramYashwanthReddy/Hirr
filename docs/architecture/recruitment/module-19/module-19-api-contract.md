# Module 19 — API Contract Specification

## 1. Scope & Objective

This document provides the complete REST API contract for Module 19 Recruitment Document, Resume & Evidence Management.

---

## 2. Recruiter & ATS Document Endpoints

### 2.1 Upload Document to Application (Recruiter / Employer)
- **Path**: `POST /api/recruitment/documents/applications/{applicationId}/upload`
- **Roles**: `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER`, `ADMIN`
- **Consumes**: `multipart/form-data`
- **Parameters**:
  * `applicationId` (path, Long)
  * `companyId` (query, optional Long)
  * `file` (multipart, required File)
  * `category` (query, optional `RecruitmentDocumentCategory`)
  * `notes` (query, optional String)
- **Response**: `201 Created` with `ApiResponse<ApplicationDocumentDto>`.

### 2.2 List Documents for Application
- **Path**: `GET /api/recruitment/documents/applications/{applicationId}`
- **Roles**: `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`, `COMPANY_ADMIN`, `ADMIN`
- **Parameters**: `applicationId` (path), `companyId` (query, optional)
- **Response**: `200 OK` with `ApiResponse<List<ApplicationDocumentDto>>`.

### 2.3 Get Document Metadata
- **Path**: `GET /api/recruitment/documents/{id}`
- **Parameters**: `id` (path), `companyId` (query, optional)
- **Response**: `200 OK` with `ApiResponse<ApplicationDocumentDto>`.

### 2.4 Download Document (Binary Attachment)
- **Path**: `GET /api/recruitment/documents/{id}/download`
- **Headers**:
  * `Content-Disposition: attachment; filename="{safeFilename}"`
  * `X-Content-Type-Options: nosniff`
- **Response**: `200 OK` with raw bytes.

### 2.5 Preview Document (Inline)
- **Path**: `GET /api/recruitment/documents/{id}/preview`
- **Headers**:
  * `Content-Disposition: inline; filename="{safeFilename}"`
  * `X-Content-Type-Options: nosniff`
  * `Content-Security-Policy: default-src 'none'; frame-ancestors 'none'; sandbox`
  * `X-Frame-Options: DENY`
- **Response**: `200 OK` with raw bytes.

### 2.6 Verify Evidence
- **Path**: `POST /api/recruitment/documents/{id}/verify`
- **Request Body**:
  ```json
  {
    "notes": "Verified against accredited credential register"
  }
  ```
- **Response**: `200 OK` with `ApiResponse<ApplicationDocumentDto>`.

### 2.7 Reject Evidence
- **Path**: `POST /api/recruitment/documents/{id}/reject`
- **Request Body**:
  ```json
  {
    "reason": "Transcript unreadable or institution not accredited"
  }
  ```
- **Response**: `200 OK` with `ApiResponse<ApplicationDocumentDto>`.

### 2.8 Deactivate Document
- **Path**: `DELETE /api/recruitment/documents/{id}`
- **Response**: `200 OK` with `ApiResponse<Void>`.

---

## 3. Candidate Application Document Endpoints

### 3.1 Upload Application Attachment
- **Path**: `POST /api/v1/candidates/applications/{applicationId}/documents`
- **Roles**: `USER`, `CANDIDATE`
- **Consumes**: `multipart/form-data`
- **Parameters**: `applicationId` (path), `file` (multipart), `category` (query), `notes` (query)
- **Response**: `201 Created` with `ApiResponse<ApplicationDocumentDto>`.

### 3.2 Attach Existing Candidate Document
- **Path**: `POST /api/v1/candidates/applications/{applicationId}/documents/attach`
- **Parameters**: `applicationId` (path), `userDocumentId` (query), `category` (query)
- **Response**: `201 Created` with `ApiResponse<ApplicationDocumentDto>`.

### 3.3 List Own Application Documents
- **Path**: `GET /api/v1/candidates/applications/{applicationId}/documents`
- **Response**: `200 OK` with `ApiResponse<List<ApplicationDocumentDto>>`.

### 3.4 Download Own Application Document
- **Path**: `GET /api/v1/candidates/applications/{applicationId}/documents/{id}/download`
- **Response**: `200 OK` with raw bytes.

