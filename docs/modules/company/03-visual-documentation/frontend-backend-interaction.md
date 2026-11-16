# company frontend/backend evidence

Mapping declarations:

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
- src/main/java/com/hyrrapp/modules/company/controller/CompanyBrandingController.java:L64 — @DeleteMapping("/api/company/{companyId}/branding/banner")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyBrandingController.java:L73 — @PutMapping("/api/company/{companyId}/branding")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyBrandingController.java:L87 — @GetMapping("/api/company/{companyId}/media")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyBrandingController.java:L96 — @PostMapping(value = "/api/company/{companyId}/media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
- src/main/java/com/hyrrapp/modules/company/controller/CompanyBrandingController.java:L108 — @DeleteMapping("/api/company/{companyId}/media/{mediaId}")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyBrandingController.java:L122 — @GetMapping("/api/companies/public/{companyId}/media")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyBrandingController.java:L128 — @GetMapping({"/api/companies/public/assets/**", "/api/company/public/assets/**"})
- src/main/java/com/hyrrapp/modules/company/controller/CompanyDuplicateController.java:L29 — @RequestMapping
- src/main/java/com/hyrrapp/modules/company/controller/CompanyDuplicateController.java:L43 — @PostMapping({"/api/v1/company-verification/check-duplicates", "/api/company/register/check-duplicates"})
- src/main/java/com/hyrrapp/modules/company/controller/CompanyDuplicateController.java:L91 — @GetMapping({"/api/admin/verifications/duplicates", "/api/super-admin/verifications/duplicates"})
- src/main/java/com/hyrrapp/modules/company/controller/CompanyDuplicateController.java:L107 — @GetMapping({"/api/admin/verifications/duplicates/{id}", "/api/super-admin/verifications/duplicates/{id}"})
- src/main/java/com/hyrrapp/modules/company/controller/CompanyDuplicateController.java:L120 — @PostMapping({"/api/admin/verifications/duplicates/{id}/resolve", "/api/super-admin/verifications/duplicates/{id}/resolve"})
- src/main/java/com/hyrrapp/modules/company/controller/CompanyDuplicateController.java:L164 — @PostMapping({"/api/admin/verifications/duplicates/{id}/assign", "/api/super-admin/verifications/duplicates/{id}/assign"})
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L23 — @RequestMapping("/api/company/{companyId}/jobs")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L31 — @GetMapping
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L48 — @GetMapping("/stats")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L55 — @GetMapping("/{jobId}")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L64 — @PostMapping
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L75 — @PutMapping("/{jobId}")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L85 — @PatchMapping("/{jobId}/status")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L96 — @PostMapping("/{jobId}/publish")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L107 — @PostMapping("/{jobId}/pause")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L118 — @PostMapping("/{jobId}/close")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L129 — @PostMapping("/{jobId}/archive")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L140 — @DeleteMapping("/{jobId}")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L149 — @PostMapping("/{jobId}/share")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L160 — @GetMapping("/{jobId}/form")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L171 — @PostMapping("/{jobId}/duplicate")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L183 — @PostMapping("/{jobId}/assign-recruiter")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L195 — @PostMapping("/{jobId}/assign-hiring-manager")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L207 — @GetMapping("/dashboard-summary")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L215 — @GetMapping("/{jobId}/activity")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L224 — @PostMapping("/{jobId}/submit-approval")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L238 — @PostMapping("/{jobId}/approve")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L252 — @PostMapping("/{jobId}/reject")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L266 — @PostMapping("/{jobId}/resume")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L279 — @PostMapping("/{jobId}/reopen")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L40 — @RequestMapping("/api/company")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L64 — @GetMapping("/owner-profile")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L73 — @PutMapping("/owner-profile")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L84 — @GetMapping("/my-memberships")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L94 — @GetMapping("/active-context")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L104 — @PutMapping("/active-context")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L116 — @DeleteMapping("/active-context")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L126 — @GetMapping("/{companyId}/dashboard")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L137 — @GetMapping("/{companyId}/verification")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L148 — @GetMapping("/{companyId}/verification/full")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L156 — @GetMapping("/{companyId}/documents")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L164 — @PostMapping(value = "/{companyId}/documents/upload", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L183 — @GetMapping("/{companyId}/documents/{documentId}/download")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L197 — @PostMapping("/{companyId}/verification/resubmit")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L211 — @PostMapping(value = "/{companyId}/verification/change-request", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L237 — @GetMapping("/{companyId}/verification/change-requests")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L248 — @GetMapping("/{companyId}/onboarding")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L278 — @GetMapping("/{companyId}/team")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L293 — @GetMapping("/{companyId}/team/stats")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L304 — @GetMapping("/{companyId}/team/{memberId}")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L316 — @PostMapping("/{companyId}/team/invite")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L333 — @GetMapping("/{companyId}/invitations")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L344 — @PostMapping("/invitations/accept")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L356 — @DeleteMapping("/{companyId}/invitations/{invitationId}")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L368 — @PostMapping("/{companyId}/invitations/{invitationId}/resend")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L380 — @GetMapping("/{companyId}/invitations/{invitationId}/emails")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L392 — @PostMapping("/{companyId}/invitations/{invitationId}/emails/{emailId}/retry")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L405 — @PostMapping("/{companyId}/ownership-transfer")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L417 — @PostMapping("/ownership-transfer/accept")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L428 — @PostMapping("/{companyId}/ownership-transfer/cancel")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L439 — @PostMapping("/ownership-transfer/reject")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L450 — @GetMapping("/{companyId}/ownership-transfer/active")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L461 — @GetMapping("/ownership-transfer/details")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L469 — @PutMapping("/{companyId}/team/{memberId}")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L482 — @DeleteMapping("/{companyId}/team/{memberId}")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L494 — @GetMapping("/{companyId}/team/deleted")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L505 — @PostMapping("/{companyId}/team/{memberId}/restore")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java:L517 — @DeleteMapping("/{companyId}/team/{memberId}/permanent")

Frontend candidates:

- frontend\app\company-admin\applications\applications.api.js
- frontend\app\company-admin\applications\applications.css
- frontend\app\company-admin\applications\applications.js
- frontend\app\company-admin\applications\index.html
- frontend\app\company-admin\audit\audit.api.js
- frontend\app\company-admin\audit\audit.css
- frontend\app\company-admin\audit\audit.js
- frontend\app\company-admin\audit\index.html
- frontend\app\company-admin\calendar\index.html
- frontend\app\company-admin\dashboard\dashboard.api.js
- frontend\app\company-admin\dashboard\dashboard.css
- frontend\app\company-admin\dashboard\dashboard.js
- frontend\app\company-admin\dashboard\index.html
- frontend\app\company-admin\index.html
- frontend\app\company-admin\intelligence\index.html
- frontend\app\company-admin\intelligence\intelligence.api.js
- frontend\app\company-admin\intelligence\intelligence.css
- frontend\app\company-admin\intelligence\intelligence.js
- frontend\app\company-admin\interviews\index.html
- frontend\app\company-admin\interviews\interviews.api.js

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as company controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
