# Module 34 — Operational API & Administration

## 1. REST Endpoints Specification

### 1.1 List Background Jobs
- **Method & Path:** `GET /api/v1/recruitment/jobs`
- **Parameters:** `tenantId` (optional), `status` (optional), `jobType` (optional), `page`, `size`
- **Response:** `ApiResponse<PageResponse<RecruitmentJobDto>>`

### 1.2 List Dead-Letter Jobs
- **Method & Path:** `GET /api/v1/recruitment/jobs/dead-letter`
- **Parameters:** `tenantId` (optional), `page`, `size`
- **Response:** `ApiResponse<PageResponse<RecruitmentJobDto>>`

### 1.3 Manually Retry a Job
- **Method & Path:** `POST /api/v1/recruitment/jobs/{jobId}/retry`
- **Body (optional):** `{"reason": "Fixed upstream credential"}`
- **Response:** `ApiResponse<RecruitmentJobDto>`
- **Audit:** Automatically logs `BACKGROUND_JOB_MANUAL_RETRY` via Module 33 audit log service.

### 1.4 Cancel a Job
- **Method & Path:** `POST /api/v1/recruitment/jobs/{jobId}/cancel`
- **Body (optional):** `{"reason": "Application withdrawn"}`
- **Response:** `ApiResponse<RecruitmentJobDto>`
- **Audit:** Automatically logs `BACKGROUND_JOB_CANCEL` via Module 33 audit log service.

### 1.5 System Metrics
- **Method & Path:** `GET /api/v1/recruitment/jobs/metrics`
- **Response:** `ApiResponse<RecruitmentJobMetricsDto>`

### 1.6 Notification Deliveries
- **Method & Path:** `GET /api/v1/recruitment/jobs/deliveries`
- **Parameters:** `tenantId` (optional), `status` (optional), `page`, `size`
- **Response:** `ApiResponse<PageResponse<RecruitmentNotificationDeliveryDto>>`

