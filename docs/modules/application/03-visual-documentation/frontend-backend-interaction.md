# application frontend/backend evidence

Mapping declarations:

- src/main/java/com/hyrrapp/modules/application/controller/AdminJobApplicationController.java:L19 — @RequestMapping({"/api/admin/applications", "/api/app/admin/applications"})
- src/main/java/com/hyrrapp/modules/application/controller/AdminJobApplicationController.java:L27 — @GetMapping
- src/main/java/com/hyrrapp/modules/application/controller/AdminJobApplicationController.java:L38 — @GetMapping("/pipeline")
- src/main/java/com/hyrrapp/modules/application/controller/AdminJobApplicationController.java:L46 — @GetMapping("/summary")
- src/main/java/com/hyrrapp/modules/application/controller/AdminJobApplicationController.java:L52 — @GetMapping("/analytics")
- src/main/java/com/hyrrapp/modules/application/controller/AdminJobApplicationController.java:L58 — @GetMapping("/{id}/full-details")
- src/main/java/com/hyrrapp/modules/application/controller/AdminJobApplicationController.java:L64 — @GetMapping("/contact-templates")
- src/main/java/com/hyrrapp/modules/application/controller/ApplicationPipelineController.java:L28 — @RequestMapping("/api/applications")
- src/main/java/com/hyrrapp/modules/application/controller/ApplicationPipelineController.java:L36 — @PatchMapping("/{id}/status")
- src/main/java/com/hyrrapp/modules/application/controller/ApplicationPipelineController.java:L45 — @PatchMapping({"/{id}/stage", "/{id}/phase"})
- src/main/java/com/hyrrapp/modules/application/controller/ApplicationPipelineController.java:L59 — @PostMapping({"/{id}/assign", "/{id}/recruiter"})
- src/main/java/com/hyrrapp/modules/application/controller/ApplicationPipelineController.java:L73 — @PostMapping("/{id}/reopen")
- src/main/java/com/hyrrapp/modules/application/controller/ApplicationPipelineController.java:L81 — @GetMapping({"/{id}/status-history", "/{id}/stage-history", "/{id}/history"})
- src/main/java/com/hyrrapp/modules/application/controller/ApplicationPipelineController.java:L93 — @GetMapping("/pipeline")
- src/main/java/com/hyrrapp/modules/application/controller/ApplicationPipelineController.java:L100 — @GetMapping("/pipeline/summary")
- src/main/java/com/hyrrapp/modules/application/controller/JobApplicationController.java:L34 — @RequestMapping({"/api/applications", "/api/v1/applications"})
- src/main/java/com/hyrrapp/modules/application/controller/JobApplicationController.java:L42 — @GetMapping({"/jobs/{jobId}/eligibility", "/v1/jobs/{jobId}/eligibility"})
- src/main/java/com/hyrrapp/modules/application/controller/JobApplicationController.java:L51 — @PostMapping
- src/main/java/com/hyrrapp/modules/application/controller/JobApplicationController.java:L61 — @PostMapping({"/jobs/{jobId}/apply", "/v1/jobs/{jobId}/apply", "/jobs/{jobId}/applications", "/v1/jobs/{jobId}/applications"})
- src/main/java/com/hyrrapp/modules/application/controller/JobApplicationController.java:L113 — @PostMapping("/{id}/withdraw")
- src/main/java/com/hyrrapp/modules/application/controller/JobApplicationController.java:L122 — @GetMapping({"", "/me"})
- src/main/java/com/hyrrapp/modules/application/controller/JobApplicationController.java:L136 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/application/controller/JobApplicationController.java:L162 — @PostMapping("/{id}/notes")
- src/main/java/com/hyrrapp/modules/application/controller/JobApplicationController.java:L176 — @PutMapping("/{id}")
- src/main/java/com/hyrrapp/modules/application/controller/JobApplicationController.java:L185 — @DeleteMapping("/{id}")
- src/main/java/com/hyrrapp/modules/application/controller/RecruiterJobApplicationController.java:L32 — @RequestMapping({"/api/recruiter/applications", "/api/v1/recruiter/applications"})
- src/main/java/com/hyrrapp/modules/application/controller/RecruiterJobApplicationController.java:L41 — @GetMapping
- src/main/java/com/hyrrapp/modules/application/controller/RecruiterJobApplicationController.java:L81 — @GetMapping("/metrics")
- src/main/java/com/hyrrapp/modules/application/controller/RecruiterJobApplicationController.java:L94 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/application/controller/RecruiterJobApplicationController.java:L107 — @RequestMapping(value = "/{id}/status", method = {RequestMethod.PATCH, RequestMethod.PUT})
- src/main/java/com/hyrrapp/modules/application/controller/RecruiterJobApplicationController.java:L131 — @PatchMapping("/{id}/stage")
- src/main/java/com/hyrrapp/modules/application/controller/RecruiterJobApplicationController.java:L155 — @GetMapping("/{id}/history")
- src/main/java/com/hyrrapp/modules/application/controller/RecruiterJobApplicationController.java:L163 — @PostMapping("/{id}/assign")
- src/main/java/com/hyrrapp/modules/application/controller/RecruiterJobApplicationController.java:L176 — @PostMapping("/{id}/unassign")
- src/main/java/com/hyrrapp/modules/application/controller/RecruiterJobApplicationController.java:L189 — @PostMapping("/bulk/status")
- src/main/java/com/hyrrapp/modules/application/controller/RecruiterJobApplicationController.java:L201 — @PostMapping("/bulk/assign")
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L21 — @RequestMapping({"/api/recruiter/pipeline", "/api/v1/recruiter/pipeline"})
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L29 — @GetMapping("/board")
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L48 — @GetMapping("/stages")
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L57 — @PostMapping("/stages")
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L67 — @PostMapping("/move")
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L77 — @PostMapping("/applications/{id}/assign")
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L87 — @PostMapping("/applications/{id}/unassign")
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L97 — @PostMapping("/applications/{id}/evaluations")
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L107 — @GetMapping("/applications/{id}/evaluations")
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L116 — @PutMapping("/evaluations/{evaluationId}")
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L128 — @PostMapping("/applications/{id}/hiring-manager")
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L138 — @PostMapping("/applications/{id}/hiring-manager/unassign")
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L148 — @PostMapping("/applications/{id}/comments")
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L158 — @GetMapping("/applications/{id}/comments")
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L167 — @DeleteMapping("/applications/{id}/comments/{commentId}")
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L177 — @PostMapping("/applications/{id}/tasks")
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L187 — @GetMapping("/applications/{id}/tasks")
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L196 — @PutMapping("/applications/{id}/tasks/{taskId}")
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L207 — @PostMapping("/applications/{id}/tasks/{taskId}/complete")
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L217 — @PostMapping("/applications/{id}/tasks/{taskId}/cancel")
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L227 — @PostMapping("/applications/{id}/tags")
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L237 — @PostMapping("/applications/{id}/next-action")
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L247 — @GetMapping("/applications/{id}/timeline")
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L256 — @PostMapping("/bulk/assign-collaborator")
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L265 — @PostMapping("/bulk/tags")
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L274 — @PostMapping("/bulk/tasks")
- src/main/java/com/hyrrapp/modules/application/transparency/controller/ApplicationTransparencyController.java:L21 — @RequestMapping({"/api/applications", "/api/v1/applications"})
- src/main/java/com/hyrrapp/modules/application/transparency/controller/ApplicationTransparencyController.java:L48 — @GetMapping("/{applicationId}/transparency")
- src/main/java/com/hyrrapp/modules/application/transparency/controller/ApplicationTransparencyController.java:L63 — @GetMapping("/{applicationId}/timeline")
- src/main/java/com/hyrrapp/modules/application/transparency/controller/ApplicationTransparencyController.java:L80 — @GetMapping("/{applicationId}/commitments")
- src/main/java/com/hyrrapp/modules/application/transparency/controller/ApplicationTransparencyController.java:L95 — @GetMapping("/{applicationId}/next-steps")
- src/main/java/com/hyrrapp/modules/application/transparency/controller/ApplicationTransparencyController.java:L105 — @GetMapping("/{applicationId}/deadlines")
- src/main/java/com/hyrrapp/modules/application/transparency/controller/RecruiterResponseCommitmentController.java:L23 — @RequestMapping({"/api/recruiter", "/api/v1/recruiter"})
- src/main/java/com/hyrrapp/modules/application/transparency/controller/RecruiterResponseCommitmentController.java:L30 — @PostMapping("/applications/{applicationId}/commitments")
- src/main/java/com/hyrrapp/modules/application/transparency/controller/RecruiterResponseCommitmentController.java:L42 — @GetMapping("/applications/{applicationId}/commitments")
- src/main/java/com/hyrrapp/modules/application/transparency/controller/RecruiterResponseCommitmentController.java:L52 — @PutMapping("/commitments/{commitmentId}/revise")
- src/main/java/com/hyrrapp/modules/application/transparency/controller/RecruiterResponseCommitmentController.java:L63 — @PostMapping("/commitments/{commitmentId}/fulfill")
- src/main/java/com/hyrrapp/modules/application/transparency/controller/RecruiterResponseCommitmentController.java:L73 — @PostMapping("/commitments/{commitmentId}/cancel")

Frontend candidates:

- frontend\app\admin\applications\api.js
- frontend\app\admin\applications\index.html
- frontend\app\admin\applications\script.js
- frontend\app\admin\applications\style.css
- frontend\app\company-admin\applications\applications.api.js
- frontend\app\company-admin\applications\applications.css
- frontend\app\company-admin\applications\applications.js
- frontend\app\company-admin\applications\index.html
- frontend\app\company-owner\recruitment\applications\applications.api.js
- frontend\app\company-owner\recruitment\applications\applications.css
- frontend\app\company-owner\recruitment\applications\applications.html
- frontend\app\company-owner\recruitment\applications\applications.js
- frontend\app\recruiter\application-details\application-details.api.js
- frontend\app\recruiter\application-details\application-details.css
- frontend\app\recruiter\application-details\application-details.html
- frontend\app\recruiter\application-details\application-details.js
- frontend\app\recruiter\applications\applications.api.js
- frontend\app\recruiter\applications\applications.css
- frontend\app\recruiter\applications\applications.html
- frontend\app\recruiter\applications\applications.js

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as application controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
