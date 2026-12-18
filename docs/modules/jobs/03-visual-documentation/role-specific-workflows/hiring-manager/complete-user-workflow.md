# HIRING_MANAGER workflow in jobs

Mapping candidates:

- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/AdminModerationController.java:L41 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/AdminModerationController.java:L55 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/AdminModerationController.java:L61 — @PatchMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/AdminModerationController.java:L74 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/AdminModerationController.java:L88 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/AdminModerationController.java:L94 — @PostMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/AdminModerationController.java:L103 — @PostMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/AdminModerationController.java:L116 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/AdminModerationController.java:L128 — @PostMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/AdminModerationController.java:L142 — @PostMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/EmployerVerificationController.java:L24 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/EmployerVerificationController.java:L35 — @PostMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/JobFraudReportController.java:L30 — @PostMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/JobFraudReportController.java:L45 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]", "[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/JobFraudReportController.java:L55 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/jobs/bulk/controller/BulkJobController.java:L26 — @RequestMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/jobs/bulk/controller/BulkJobController.java:L60 — @GetMapping("/template")
- src/main/java/com/hyrrapp/modules/jobs/bulk/controller/BulkJobController.java:L72 — @GetMapping("/template/fields")
- src/main/java/com/hyrrapp/modules/jobs/bulk/controller/BulkJobController.java:L80 — @PostMapping(value = "/validate", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
- src/main/java/com/hyrrapp/modules/jobs/bulk/controller/BulkJobController.java:L112 — @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
- src/main/java/com/hyrrapp/modules/jobs/bulk/controller/BulkJobController.java:L187 — @GetMapping("/batches/{batchReference}")
- src/main/java/com/hyrrapp/modules/jobs/bulk/controller/BulkJobController.java:L208 — @GetMapping("/batches/{batchReference}/errors-csv")
- src/main/java/com/hyrrapp/modules/jobs/bulk/controller/BulkJobController.java:L232 — @GetMapping("/export")
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminJobController.java:L29 — @RequestMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/jobs/controller/AdminJobController.java:L36 — @GetMapping("/dashboard")

Full workflow and failure/recovery paths are unverified.

```mermaid
flowchart TD
 A[Role caller] --> B[Security checks]
 B --> C[Controller mapping]
 C --> D[Operation detail requires method audit]
```
