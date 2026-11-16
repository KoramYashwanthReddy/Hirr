# jobs frontend/backend evidence

Mapping declarations:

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
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminJobController.java:L45 — @GetMapping("/companies")
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminJobController.java:L53 — @GetMapping
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminJobController.java:L72 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminJobController.java:L81 — @PostMapping("/{id}/action")
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminJobController.java:L91 — @PostMapping("/{id}/publish")
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminJobController.java:L103 — @PostMapping("/{id}/pause")
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminJobController.java:L115 — @PostMapping("/{id}/resume")
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminJobController.java:L127 — @PostMapping("/{id}/close")
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminJobController.java:L139 — @PostMapping("/{id}/reopen")
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminJobController.java:L151 — @PostMapping("/{id}/approve")
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminJobController.java:L163 — @PostMapping("/{id}/reject")
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminJobController.java:L174 — @PostMapping("/{id}/suspend")
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminJobController.java:L185 — @PostMapping("/{id}/restore")
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminJobController.java:L196 — @GetMapping("/{id}/reports")
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminJobController.java:L205 — @GetMapping("/{id}/audit")
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminJobController.java:L217 — @GetMapping("/moderation")
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminJobController.java:L232 — @PostMapping("/moderation/{reportId}/decision")
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminPosterVerificationController.java:L24 — @RequestMapping({"/api/v1/jobs/admin/poster-verifications", "/api/jobs/admin/poster-verifications"})
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminPosterVerificationController.java:L31 — @GetMapping
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminPosterVerificationController.java:L42 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminPosterVerificationController.java:L61 — @PostMapping("/{id}/review")
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminPosterVerificationController.java:L74 — @PostMapping("/{id}/approve")
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminPosterVerificationController.java:L96 — @PostMapping("/{id}/reject")
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminPosterVerificationController.java:L118 — @PostMapping("/users/{userId}/suspend")
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminPosterVerificationController.java:L132 — @PostMapping("/users/{userId}/reinstate")
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminPosterVerificationController.java:L144 — @PostMapping("/users/{userId}/revoke")
- src/main/java/com/hyrrapp/modules/jobs/controller/IndividualPosterController.java:L20 — @RequestMapping({"/api/v1/jobs/poster", "/api/jobs/poster"})
- src/main/java/com/hyrrapp/modules/jobs/controller/IndividualPosterController.java:L26 — @GetMapping("/eligibility")
- src/main/java/com/hyrrapp/modules/jobs/controller/IndividualPosterController.java:L38 — @PostMapping("/verify")
- src/main/java/com/hyrrapp/modules/jobs/controller/IndividualPosterController.java:L52 — @GetMapping("/verification")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobCollectionController.java:L24 — @RequestMapping("/api/users/me/job-collections")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobCollectionController.java:L30 — @PostMapping
- src/main/java/com/hyrrapp/modules/jobs/controller/JobCollectionController.java:L39 — @GetMapping
- src/main/java/com/hyrrapp/modules/jobs/controller/JobCollectionController.java:L47 — @GetMapping("/{collectionId}")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobCollectionController.java:L56 — @GetMapping("/{collectionId}/jobs")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobCollectionController.java:L69 — @PatchMapping("/{collectionId}")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobCollectionController.java:L79 — @DeleteMapping("/{collectionId}")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobCollectionController.java:L88 — @PutMapping("/{collectionId}/jobs/{jobId}")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobCollectionController.java:L98 — @DeleteMapping("/{collectionId}/jobs/{jobId}")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobFeedbackController.java:L19 — @RequestMapping("/api/jobs/{jobId}/feedback")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobFeedbackController.java:L25 — @PostMapping
- src/main/java/com/hyrrapp/modules/jobs/controller/JobFeedbackController.java:L41 — @GetMapping("/my")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L30 — @RequestMapping({"/api/v1/jobs/manage", "/api/jobs/manage"})
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L104 — @PostMapping
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L161 — @PostMapping("/draft")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L217 — @PutMapping("/draft/{id}")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L240 — @GetMapping("/drafts")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L259 — @GetMapping("/form-config")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L265 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L285 — @GetMapping("/{id}/audit")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L308 — @PutMapping("/{id}")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L341 — @PatchMapping("/{id}/status")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L367 — @PostMapping("/{id}/publish")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L423 — @PostMapping("/{id}/schedule")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L480 — @PostMapping("/{id}/cancel-schedule")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L499 — @PostMapping("/{id}/submit-approval")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L527 — @PostMapping("/{id}/approve")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L548 — @PostMapping("/{id}/reject")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L569 — @PostMapping("/{id}/pause")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L588 — @PostMapping("/{id}/resume")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L607 — @PostMapping("/{id}/close")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L628 — @PostMapping("/{id}/reopen")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L647 — @PostMapping("/{id}/archive")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L674 — @DeleteMapping("/{id}")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L688 — @PostMapping(path = {"/{id}/duplicate", "/{id}/clone"})
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L706 — @GetMapping("/mine")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L722 — @GetMapping("/company/{companyId}")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L745 — @GetMapping("/stats")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L759 — @GetMapping("/entitlements")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L785 — @GetMapping("/entitlements/preflight")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L815 — @GetMapping("/{id}/screening-questions")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L833 — @PutMapping("/{id}/screening-questions")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L852 — @DeleteMapping("/{id}/screening-questions")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L870 — @GetMapping("/screening-templates")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java:L884 — @PostMapping("/{id}/screening-questions/from-template")

Frontend candidates:

- frontend\app\admin\jobs\index.html
- frontend\app\admin\jobs\jobs.api.js
- frontend\app\admin\jobs\jobs.css
- frontend\app\admin\jobs\jobs.js
- frontend\app\admin\trusted-job-search-governance.js
- frontend\app\company-admin\jobs\index.html
- frontend\app\company-admin\jobs\jobs.api.js
- frontend\app\company-admin\jobs\jobs.css
- frontend\app\company-admin\jobs\jobs.js
- frontend\app\company-owner\recruitment\jobs\jobs.api.js
- frontend\app\company-owner\recruitment\jobs\jobs.css
- frontend\app\company-owner\recruitment\jobs\jobs.html
- frontend\app\company-owner\recruitment\jobs\jobs.js
- frontend\app\hiring-manager\jobs\index.html
- frontend\app\hiring-manager\jobs\jobs.css
- frontend\app\hiring-manager\jobs\jobs.js
- frontend\app\individual-poster\jobs\jobs.css
- frontend\app\individual-poster\jobs\jobs.html
- frontend\app\individual-poster\jobs\jobs.js
- frontend\app\recruiter\jobs\jobs.api.js

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as jobs controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
