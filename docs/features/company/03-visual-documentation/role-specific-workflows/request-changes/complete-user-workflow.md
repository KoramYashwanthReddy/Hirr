# REQUEST_CHANGES workflow in company

Mapping candidates:

- src/main/java/com/hyrrapp/modules/company/controller/AdminCompanyController.java:L23 — @RequestMapping({"/api/admin/companies", "/api/app/admin/companies"})
- src/main/java/com/hyrrapp/modules/company/controller/AdminCompanyController.java:L29 — @GetMapping
- src/main/java/com/hyrrapp/modules/company/controller/AdminCompanyController.java:L44 — @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
- src/main/java/com/hyrrapp/modules/company/controller/AdminCompanyController.java:L54 — @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
- src/main/java/com/hyrrapp/modules/company/controller/AdminCompanyController.java:L66 — @GetMapping("/stats")
- src/main/java/com/hyrrapp/modules/company/controller/AdminCompanyController.java:L72 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/company/controller/AdminCompanyController.java:L78 — @GetMapping("/{id}/team")
- src/main/java/com/hyrrapp/modules/company/controller/AdminCompanyController.java:L92 — @GetMapping("/{id}/jobs")
- src/main/java/com/hyrrapp/modules/company/controller/AdminCompanyController.java:L107 — @GetMapping("/{id}/activity")
- src/main/java/com/hyrrapp/modules/company/controller/AdminCompanyController.java:L115 — @DeleteMapping("/{id}")
- src/main/java/com/hyrrapp/modules/company/controller/AdminCompanyController.java:L124 — @PostMapping("/{id}/restore")
- src/main/java/com/hyrrapp/modules/company/controller/AdminCompanyController.java:L133 — @DeleteMapping("/{id}/purge")
- src/main/java/com/hyrrapp/modules/company/controller/AdminVerificationCenterController.java:L20 — @RequestMapping({"/api/admin/verifications", "/api/app/admin/verifications", "/api/super-admin/verifications"})
- src/main/java/com/hyrrapp/modules/company/controller/AdminVerificationCenterController.java:L27 — @GetMapping
- src/main/java/com/hyrrapp/modules/company/controller/AdminVerificationCenterController.java:L45 — @GetMapping("/{caseId}")
- src/main/java/com/hyrrapp/modules/company/controller/AdminVerificationCenterController.java:L52 — @PostMapping("/{caseId}/stages/{stageType}/approve")
- src/main/java/com/hyrrapp/modules/company/controller/AdminVerificationCenterController.java:L63 — @PostMapping("/{caseId}/request-changes")
- src/main/java/com/hyrrapp/modules/company/controller/AdminVerificationCenterController.java:L73 — @PostMapping("/{caseId}/reject")
- src/main/java/com/hyrrapp/modules/company/controller/AdminVerificationCenterController.java:L83 — @PostMapping("/{caseId}/notes")
- src/main/java/com/hyrrapp/modules/company/controller/AdminVerificationCenterController.java:L93 — @PostMapping("/{caseId}/assign")
- src/main/java/com/hyrrapp/modules/company/controller/AdminVerificationCenterController.java:L103 — @PostMapping("/{caseId}/escalate")
- src/main/java/com/hyrrapp/modules/company/controller/AdminVerificationCenterController.java:L113 — @GetMapping("/{caseId}/documents/{docType}/versions")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyBrandingController.java:L35 — @PostMapping(value = "/api/company/{companyId}/branding/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
- src/main/java/com/hyrrapp/modules/company/controller/CompanyBrandingController.java:L45 — @DeleteMapping("/api/company/{companyId}/branding/logo")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyBrandingController.java:L54 — @PostMapping(value = "/api/company/{companyId}/branding/banner", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)

Full workflow and failure/recovery paths are unverified.

```mermaid
flowchart TD
 A[Role caller] --> B[Security checks]
 B --> C[Controller mapping]
 C --> D[Operation detail requires method audit]
```
