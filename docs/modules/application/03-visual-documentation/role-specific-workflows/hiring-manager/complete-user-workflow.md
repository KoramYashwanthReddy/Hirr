# HIRING_MANAGER workflow in application

Mapping candidates:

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

Full workflow and failure/recovery paths are unverified.

```mermaid
flowchart TD
 A[Role caller] --> B[Security checks]
 B --> C[Controller mapping]
 C --> D[Operation detail requires method audit]
```
