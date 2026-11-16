# candidate frontend/backend evidence

Mapping declarations:

- src/main/java/com/hyrrapp/modules/candidate/analytics/controller/CandidateCareerAnalyticsController.java:L25 — @RequestMapping("/api/v1/candidates/analytics")
- src/main/java/com/hyrrapp/modules/candidate/analytics/controller/CandidateCareerAnalyticsController.java:L37 — @GetMapping("/overview")
- src/main/java/com/hyrrapp/modules/candidate/analytics/controller/CandidateCareerAnalyticsController.java:L48 — @GetMapping("/funnel")
- src/main/java/com/hyrrapp/modules/candidate/analytics/controller/CandidateCareerAnalyticsController.java:L59 — @GetMapping("/interviews")
- src/main/java/com/hyrrapp/modules/candidate/analytics/controller/CandidateCareerAnalyticsController.java:L70 — @GetMapping("/response-times")
- src/main/java/com/hyrrapp/modules/candidate/analytics/controller/CandidateCareerAnalyticsController.java:L81 — @GetMapping("/time-series")
- src/main/java/com/hyrrapp/modules/candidate/analytics/controller/CandidateCareerAnalyticsController.java:L90 — @GetMapping("/comparison")
- src/main/java/com/hyrrapp/modules/candidate/analytics/controller/CandidateCareerAnalyticsController.java:L100 — @GetMapping("/drill-down")
- src/main/java/com/hyrrapp/modules/candidate/analytics/controller/CandidateCareerAnalyticsController.java:L112 — @GetMapping("/export/csv")
- src/main/java/com/hyrrapp/modules/candidate/analytics/controller/CandidateCareerAnalyticsController.java:L131 — @GetMapping("/preferences")
- src/main/java/com/hyrrapp/modules/candidate/analytics/controller/CandidateCareerAnalyticsController.java:L139 — @PutMapping("/preferences")
- src/main/java/com/hyrrapp/modules/candidate/analytics/controller/CandidateCareerAnalyticsController.java:L148 — @GetMapping("/entitlements")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateApplicationDocumentController.java:L21 — @RequestMapping({"/api/v1/candidates/applications/{applicationId}/documents", "/api/candidates/applications/{applicationId}/documents"})
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateApplicationDocumentController.java:L28 — @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateApplicationDocumentController.java:L42 — @PostMapping("/attach")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateApplicationDocumentController.java:L55 — @GetMapping
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateApplicationDocumentController.java:L65 — @GetMapping("/{id}/download")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateProfileController.java:L18 — @RequestMapping("/api/v1/candidates")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateProfileController.java:L26 — @GetMapping("/me/profile")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateProfileController.java:L33 — @PostMapping("/me/profile/initialize")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateProfileController.java:L41 — @PutMapping("/me/profile")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateProfileController.java:L49 — @GetMapping("/{candidateId}/profile")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateProfileController.java:L57 — @GetMapping("/me/completeness")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateProfileController.java:L64 — @PutMapping("/me/visibility")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateProfileController.java:L72 — @GetMapping("/me/privacy")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateProfileController.java:L79 — @PutMapping("/me/privacy")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateProfileController.java:L89 — @GetMapping("/me/applications")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateProfileController.java:L96 — @GetMapping("/me/applications/{applicationId}")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateProfileController.java:L106 — @GetMapping("/me/skills")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateProfileController.java:L113 — @PostMapping("/me/skills")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateProfileController.java:L122 — @PutMapping("/me/skills/{id}")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateProfileController.java:L131 — @DeleteMapping("/me/skills/{id}")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateProfileController.java:L141 — @GetMapping("/me/employment")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateProfileController.java:L148 — @PostMapping("/me/employment")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateProfileController.java:L157 — @PutMapping("/me/employment/{id}")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateProfileController.java:L166 — @DeleteMapping("/me/employment/{id}")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateProfileController.java:L176 — @GetMapping("/me/education")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateProfileController.java:L183 — @PostMapping("/me/education")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateProfileController.java:L192 — @PutMapping("/me/education/{id}")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateProfileController.java:L201 — @DeleteMapping("/me/education/{id}")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateProfileController.java:L211 — @GetMapping("/me/certifications")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateProfileController.java:L218 — @PostMapping("/me/certifications")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateProfileController.java:L227 — @PutMapping("/me/certifications/{id}")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateProfileController.java:L236 — @DeleteMapping("/me/certifications/{id}")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateProfileController.java:L246 — @GetMapping("/me/projects")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateProfileController.java:L253 — @PostMapping("/me/projects")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateProfileController.java:L262 — @PutMapping("/me/projects/{id}")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateProfileController.java:L271 — @DeleteMapping("/me/projects/{id}")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L27 — @RequestMapping("/api/v1/candidates")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L130 — @PostMapping("/me/resumes/{id}/extract")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L141 — @GetMapping("/me/resumes/{id}/extraction")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L152 — @GetMapping(value = "/me/resumes/{id}/normalized-text", produces = MediaType.TEXT_PLAIN_VALUE)
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L166 — @GetMapping("/me/resumes/{id}/layout")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L177 — @GetMapping("/me/resumes/{id}/versions/{versionNumber}/layout")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L189 — @PostMapping("/me/resumes/{id}/adapt-layout")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L200 — @GetMapping("/me/resumes/{id}/sections")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L212 — @GetMapping("/me/resumes/{id}/versions/{versionNumber}/sections")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L225 — @PostMapping("/me/resumes/{id}/recognize-sections")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L237 — @GetMapping("/me/resumes/{id}/contact")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L249 — @GetMapping("/me/resumes/{id}/versions/{versionNumber}/contact")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L262 — @PostMapping("/me/resumes/{id}/extract-contact")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L274 — @GetMapping("/me/resumes/{id}/experience")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L286 — @GetMapping("/me/resumes/{id}/versions/{versionNumber}/experience")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L299 — @PostMapping("/me/resumes/{id}/extract-experience")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L311 — @GetMapping("/me/resumes/{id}/qualifications")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L323 — @GetMapping("/me/resumes/{id}/versions/{versionNumber}/qualifications")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L336 — @PostMapping("/me/resumes/{id}/extract-qualifications")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L348 — @GetMapping("/me/resumes/{id}/skills")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L360 — @GetMapping("/me/resumes/{id}/versions/{versionNumber}/skills")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L373 — @PostMapping("/me/resumes/{id}/canonicalize-skills")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L385 — @GetMapping("/me/resumes/{id}/timeline")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L397 — @GetMapping("/me/resumes/{id}/versions/{versionNumber}/timeline")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L410 — @PostMapping({"/me/resumes/{id}/timeline/calculate", "/me/resumes/{id}/calculate-timeline"})
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L422 — @GetMapping({"/me/resumes/{id}/quality-assessment", "/me/resumes/{id}/quality"})
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L434 — @GetMapping({"/me/resumes/{id}/versions/{versionNumber}/quality-assessment", "/me/resumes/{id}/versions/{versionNumber}/quality"})
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L447 — @PostMapping({"/me/resumes/{id}/quality-assessment/recalculate", "/me/resumes/{id}/assess-quality", "/me/resumes/{id}/calculate-quality"})
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L459 — @GetMapping({"/me/resumes/{id}/provenance", "/me/resumes/{id}/evidence"})
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L471 — @GetMapping({"/me/resumes/{id}/versions/{versionNumber}/provenance", "/me/resumes/{id}/versions/{versionNumber}/evidence"})
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L484 — @PostMapping({"/me/resumes/{id}/provenance/recalculate", "/me/resumes/{id}/trace-provenance", "/me/resumes/{id}/trace-evidence"})
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L496 — @PostMapping({"/me/resumes/{id}/processing-jobs", "/me/resumes/{id}/start-processing"})
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L509 — @GetMapping({"/me/resumes/{id}/processing-job", "/me/resumes/{id}/latest-processing-job"})
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L521 — @GetMapping("/me/processing-jobs/{jobId}")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L533 — @GetMapping("/me/processing-jobs/{jobId}/stages")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L545 — @GetMapping("/me/processing-jobs/{jobId}/attempts")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L557 — @PostMapping("/me/processing-jobs/{jobId}/retry")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L569 — @PostMapping("/me/processing-jobs/{jobId}/cancel")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L581 — @GetMapping("/resumes/config")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L587 — @PostMapping(value = "/me/resumes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L598 — @PostMapping(value = "/me/resumes/{id}/version", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L609 — @GetMapping("/me/resumes")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L616 — @GetMapping("/me/resumes/{id}")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L624 — @GetMapping("/me/resumes/{id}/versions")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L636 — @GetMapping("/me/resumes/{id}/versions/{versionNumber}")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L648 — @GetMapping("/me/resumes/{id}/versions/{versionNumber}/extraction")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L661 — @GetMapping("/me/resumes/{id}/versions/{versionNumber}/parsing-result")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L674 — @PostMapping(value = "/me/resumes/{id}/replace", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L689 — @GetMapping("/me/resumes/{id}/audits")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L701 — @PutMapping("/me/resumes/{id}/default")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L709 — @DeleteMapping("/me/resumes/{id}")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java:L717 — @GetMapping("/me/resumes/{id}/download")

Frontend candidates:

- frontend\app\company-owner\recruitment\candidates\candidates.api.js
- frontend\app\company-owner\recruitment\candidates\candidates.css
- frontend\app\company-owner\recruitment\candidates\candidates.html
- frontend\app\company-owner\recruitment\candidates\candidates.js
- frontend\app\hiring-manager\candidates\candidates.js
- frontend\app\hiring-manager\candidates\index.html
- frontend\app\interviewer\candidate-profile\candidate-profile.api.js
- frontend\app\interviewer\candidate-profile\candidate-profile.css
- frontend\app\interviewer\candidate-profile\candidate-profile.html
- frontend\app\interviewer\candidate-profile\candidate-profile.js
- frontend\app\interviewer\candidates\candidates.api.js
- frontend\app\interviewer\candidates\candidates.css
- frontend\app\interviewer\candidates\candidates.html
- frontend\app\interviewer\candidates\candidates.js
- frontend\app\recruiter\candidate-profile\candidate-profile.api.js
- frontend\app\recruiter\candidate-profile\candidate-profile.css
- frontend\app\recruiter\candidate-profile\candidate-profile.html
- frontend\app\recruiter\candidate-profile\candidate-profile.js
- frontend\app\recruiter\candidates\candidates.api.js
- frontend\app\recruiter\candidates\candidates.css

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as candidate controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
