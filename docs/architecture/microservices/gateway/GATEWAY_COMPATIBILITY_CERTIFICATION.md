# Gateway Compatibility Certification Report

## 1. Compatibility Overview

A core requirement of Module 14 is ensuring that all perimeter security, routing, and timeout governance preserve full backward compatibility with existing HirrApp frontend clients, backend domain controllers, and the Dynamic Job Form Engine. The gateway must operate as a transparent, high-performance Strangler Fig reverse proxy.

---

## 2. API Contract & Frontend Compatibility

### 2.1 Route & Path Compatibility
* Both canonical versioned paths (`/api/v1/*`) and legacy unversioned paths (`/api/*`) are fully supported.
* Both singular and plural variants are mapped to prevent broken links (e.g., `/api/subscription/**`, `/api/subscriptions/**`, `/api/v1/subscriptions/**` all forward seamlessly to the `billing` microservice).
* Query strings are preserved intact during forwarding (e.g., `/api/v1/jobs?status=OPEN&page=0&size=20`).

### 2.2 Error Envelope Compatibility
* All gateway-generated errors adhere to the unified `GatewayErrorResponse` JSON envelope:
  ```json
  {
    "timestamp": "2026-10-24T14:15:00Z",
    "status": 401,
    "code": "GATEWAY_UNAUTHORIZED",
    "message": "Authentication required: Missing or empty Authorization Bearer token",
    "path": "/api/v1/jobs",
    "correlationId": "corr-uuid-12345"
  }
  ```
* Frontend HTTP interceptors in `src/main/resources/static/js/api/` rely on `error.code` and `error.status` for automated token refresh, session expiry prompts, and toast notifications. All status codes and codes remain identical.

### 2.3 Upload & Download Compatibility
* **Payload Limit**: The `UPLOAD` profile permits payloads up to 10 MB (10,485,760 bytes), accommodating resumes (PDF, DOCX) and company KYC verification documents.
* **Timeout Profile**: `UPLOAD` and `DOWNLOAD` profiles assign a 15,000 ms (15s) read timeout, preventing premature disconnections during file transfer over slower client networks.
* **Multipart Handling**: Gateway forwards the raw multipart byte stream with preserved `Content-Type: multipart/form-data; boundary=...` headers.

---

## 3. Dynamic Job Form Engine Compatibility

The Dynamic Job Form Engine allows recruiters and company admins to publish configurable form schemas with versioning, dynamic conditional fields, and validation rules. Job seekers submit complex responses against these schemas.

* **Payload Limit**: The `FORM` profile assigns a 5 MB payload limit (5,242,880 bytes), guaranteeing that extensive nested responses, custom essay answers, and dynamic field arrays are not prematurely rejected with HTTP 413.
* **Business Validation Separation**: The gateway enforces only transport-level constraints (URI length, header size, total payload size). Domain-level validation (required fields, regex patterns, version validation) remains strictly inside the Core Monolith's Application domain.
* **Verified in Test**: `testDynamicJobFormSubmissionAllowed` verifies that large form submission payloads (~500 KB) pass through to downstream handlers without alteration or truncation.

---

## 4. Critical HirrApp Workflow Verification

| Domain Workflow | Public/Protected | Target Destination | Timeout Profile | Limit Profile | Verification Status |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Authentication (Login/Register)** | Public | `core` (Auth Domain) | `FAST_API` (2s) | `AUTH` (64 KB) | **PASS** |
| **Job Posting & Form Publishing** | Protected (Recruiter/Admin) | `core` (Job Domain) | `STANDARD_API` (4s) | `FORM` (5 MB) | **PASS** |
| **Application Submission** | Protected (Candidate) | `core` (App Domain) | `STANDARD_API` (4s) | `FORM` (5 MB) | **PASS** |
| **Resume & Document Upload** | Protected (Candidate/Company) | `core` (File Domain) | `UPLOAD` (15s) | `UPLOAD` (10 MB) | **PASS** |
| **Interview Scheduling** | Protected (Recruiter/Candidate)| `core` (Interview Domain)| `STANDARD_API` (4s) | `STANDARD` (1 MB) | **PASS** |
| **Subscription & Checkout** | Protected (All Roles) | `billing` (Microservice) | `STANDARD_API` (4s) | `STANDARD` (1 MB) | **PASS** |
| **Notification Feeds** | Protected (All Roles) | `notification` (Service) | `STANDARD_API` (4s) | `STANDARD` (1 MB) | **PASS** |
| **Platform Governance & Audit** | Protected (`ADMIN`, `SUPER_ADMIN`) | `core` (Superadmin Domain)| `STANDARD_API` (4s) | `UPLOAD` (10 MB) | **PASS** |
| **Job Search & Recommendations** | Public / Protected | `core` (Search/AI Domain)| `COMPLEX_API` (8s) | `STANDARD` (1 MB) | **PASS** |

---

## 5. Compatibility Conclusion

All critical client workflows, legacy endpoints, and canonical v1 routes remain 100% backward-compatible. No frontend refactoring or breaking contract changes are required.
