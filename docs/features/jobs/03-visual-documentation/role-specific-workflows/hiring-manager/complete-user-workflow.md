# HIRING_MANAGER workflow in jobs

Mapping candidates:

- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/AdminModerationController.java:L41 — @GetMapping({"/api/v1/admin/job-reports", "/api/admin/job-reports"})
- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/AdminModerationController.java:L55 — @GetMapping({"/api/v1/admin/job-reports/{reportId}", "/api/admin/job-reports/{reportId}"})
- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/AdminModerationController.java:L61 — @PatchMapping({"/api/v1/admin/job-reports/{reportId}/status", "/api/admin/job-reports/{reportId}/status"})
- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/AdminModerationController.java:L74 — @GetMapping({"/api/v1/admin/job-risk-assessments", "/api/admin/job-risk-assessments"})
- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/AdminModerationController.java:L88 — @GetMapping({"/api/v1/admin/job-risk-assessments/job/{jobId}", "/api/admin/job-risk-assessments/job/{jobId}"})
- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/AdminModerationController.java:L94 — @PostMapping({"/api/v1/admin/jobs/{jobId}/assess-risk", "/api/admin/jobs/{jobId}/assess-risk"})
- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/AdminModerationController.java:L103 — @PostMapping({"/api/v1/admin/job-risk-assessments/{assessmentId}/override", "/api/admin/job-risk-assessments/{assessmentId}/override"})
- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/AdminModerationController.java:L116 — @GetMapping({"/api/v1/admin/job-verification-requests", "/api/admin/job-verification-requests"})
- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/AdminModerationController.java:L128 — @PostMapping({"/api/v1/admin/job-verification-requests/{requestId}/decision", "/api/admin/job-verification-requests/{requestId}/decision"})
- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/AdminModerationController.java:L142 — @PostMapping({"/api/v1/admin/moderation/jobs/{jobId}/decision", "/api/admin/moderation/jobs/{jobId}/decision"})
- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/EmployerVerificationController.java:L24 — @GetMapping({"/api/v1/employer/verification", "/api/employer/verification"})
- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/EmployerVerificationController.java:L35 — @PostMapping({"/api/v1/employer/verification", "/api/employer/verification"})
- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/JobFraudReportController.java:L30 — @PostMapping({"/api/v1/jobs/{jobId}/reports", "/api/jobs/{jobId}/reports"})
- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/JobFraudReportController.java:L45 — @GetMapping({"/api/v1/my/job-reports", "/api/my/job-reports", "/api/v1/jobs/my/reports", "/api/jobs/my/reports"})
- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/JobFraudReportController.java:L55 — @GetMapping({"/api/v1/my/job-reports/paginated", "/api/my/job-reports/paginated"})
- src/main/java/com/hyrrapp/modules/jobs/bulk/controller/BulkJobController.java:L26 — @RequestMapping("/api/v1/jobs/bulk")
- src/main/java/com/hyrrapp/modules/jobs/bulk/controller/BulkJobController.java:L60 — @GetMapping("/template")
- src/main/java/com/hyrrapp/modules/jobs/bulk/controller/BulkJobController.java:L72 — @GetMapping("/template/fields")
- src/main/java/com/hyrrapp/modules/jobs/bulk/controller/BulkJobController.java:L80 — @PostMapping(value = "/validate", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
- src/main/java/com/hyrrapp/modules/jobs/bulk/controller/BulkJobController.java:L112 — @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
- src/main/java/com/hyrrapp/modules/jobs/bulk/controller/BulkJobController.java:L187 — @GetMapping("/batches/{batchReference}")
- src/main/java/com/hyrrapp/modules/jobs/bulk/controller/BulkJobController.java:L208 — @GetMapping("/batches/{batchReference}/errors-csv")
- src/main/java/com/hyrrapp/modules/jobs/bulk/controller/BulkJobController.java:L232 — @GetMapping("/export")
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminJobController.java:L29 — @RequestMapping({"/api/admin/jobs", "/api/app/admin/jobs"})
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminJobController.java:L36 — @GetMapping("/dashboard")

Full workflow and failure/recovery paths are unverified.

```mermaid
flowchart TD
 A[Role caller] --> B[Security checks]
 B --> C[Controller mapping]
 C --> D[Operation detail requires method audit]
```
