# resumeintelligence frontend/backend evidence

Mapping declarations:

- src/main/java/com/hyrrapp/modules/resumeintelligence/alignment/controller/ResumeJobAlignmentController.java:L32 — @GetMapping("/api/v1/candidates/me/resume-intelligence/jobs/eligible")
- src/main/java/com/hyrrapp/modules/resumeintelligence/alignment/controller/ResumeJobAlignmentController.java:L46 — @PostMapping("/api/v1/candidates/me/resume-intelligence/jobs/{jobId}/alignment")
- src/main/java/com/hyrrapp/modules/resumeintelligence/alignment/controller/ResumeJobAlignmentController.java:L62 — @GetMapping("/api/v1/candidates/me/resume-intelligence/jobs/{jobId}/alignment")
- src/main/java/com/hyrrapp/modules/resumeintelligence/alignment/controller/ResumeJobAlignmentController.java:L77 — @GetMapping("/api/v1/recruiter/jobs/{jobId}/candidates/{candidateId}/alignment")
- src/main/java/com/hyrrapp/modules/resumeintelligence/candidate/controller/CandidateResumeIntelligenceController.java:L25 — @RequestMapping({"/api/v1/candidates/me/resume-intelligence", "/api/candidates/me/resume-intelligence"})
- src/main/java/com/hyrrapp/modules/resumeintelligence/candidate/controller/CandidateResumeIntelligenceController.java:L33 — @GetMapping("/dashboard")
- src/main/java/com/hyrrapp/modules/resumeintelligence/candidate/controller/CandidateResumeIntelligenceController.java:L41 — @GetMapping("/resumes/{documentId}")
- src/main/java/com/hyrrapp/modules/resumeintelligence/candidate/controller/CandidateResumeIntelligenceController.java:L50 — @PostMapping("/resumes/{documentId}/retry")
- src/main/java/com/hyrrapp/modules/resumeintelligence/candidate/controller/CandidateResumeIntelligenceController.java:L59 — @PostMapping("/resumes/{documentId}/stages/create")
- src/main/java/com/hyrrapp/modules/resumeintelligence/candidate/controller/CandidateResumeIntelligenceController.java:L72 — @PutMapping("/staging/{stagingId}/draft")
- src/main/java/com/hyrrapp/modules/resumeintelligence/candidate/controller/CandidateResumeIntelligenceController.java:L86 — @PostMapping("/staging/{stagingId}/submit")
- src/main/java/com/hyrrapp/modules/resumeintelligence/candidate/controller/CandidateResumeIntelligenceController.java:L100 — @PostMapping("/staging/{stagingId}/approve")
- src/main/java/com/hyrrapp/modules/resumeintelligence/comparison/controller/ResumeVersionComparisonController.java:L21 — @RequestMapping({"/api/v1/candidates/me/resume-intelligence", "/api/candidates/me/resume-intelligence"})
- src/main/java/com/hyrrapp/modules/resumeintelligence/comparison/controller/ResumeVersionComparisonController.java:L28 — @GetMapping("/resumes/{documentId}/versions")
- src/main/java/com/hyrrapp/modules/resumeintelligence/comparison/controller/ResumeVersionComparisonController.java:L37 — @PostMapping("/resumes/{documentId}/compare")
- src/main/java/com/hyrrapp/modules/resumeintelligence/comparison/controller/ResumeVersionComparisonController.java:L49 — @GetMapping("/resumes/{documentId}/compare")
- src/main/java/com/hyrrapp/modules/resumeintelligence/controller/ResumeIntelligenceAdminController.java:L28 — @RequestMapping({"/api/v1/admin/resume-intelligence", "/api/admin/resume-intelligence"})
- src/main/java/com/hyrrapp/modules/resumeintelligence/controller/ResumeIntelligenceAdminController.java:L35 — @GetMapping("/readiness")
- src/main/java/com/hyrrapp/modules/resumeintelligence/controller/ResumeIntelligenceAdminController.java:L42 — @GetMapping("/components")
- src/main/java/com/hyrrapp/modules/resumeintelligence/controller/ResumeIntelligenceAdminController.java:L49 — @GetMapping("/modules")
- src/main/java/com/hyrrapp/modules/resumeintelligence/controller/ResumeIntelligenceAdminController.java:L56 — @GetMapping("/risks")
- src/main/java/com/hyrrapp/modules/resumeintelligence/controller/ResumeIntelligenceAdminController.java:L63 — @GetMapping("/diagnostics")
- src/main/java/com/hyrrapp/modules/resumeintelligence/controller/ResumeIntelligenceAdminController.java:L70 — @PostMapping("/verify")
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/controller/ResumeDuplicateDetectionController.java:L36 — @PostMapping("/api/v1/candidates/me/resumes/duplicate-check")
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/controller/ResumeDuplicateDetectionController.java:L47 — @GetMapping("/api/v1/candidates/me/resumes/{documentId}/duplicate-check")
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/controller/ResumeDuplicateDetectionController.java:L62 — @GetMapping({"/api/v1/admin/duplicate-cases", "/api/admin/duplicate-cases"})
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/controller/ResumeDuplicateDetectionController.java:L78 — @GetMapping({"/api/v1/admin/duplicate-cases/{caseId}", "/api/admin/duplicate-cases/{caseId}"})
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/controller/ResumeDuplicateDetectionController.java:L88 — @PostMapping({"/api/v1/admin/duplicate-cases/{caseId}/review", "/api/admin/duplicate-cases/{caseId}/review"})
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/controller/ResumeDuplicateDetectionController.java:L99 — @PostMapping({"/api/v1/admin/duplicate-cases/{caseId}/reconcile", "/api/admin/duplicate-cases/{caseId}/reconcile"})
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/controller/ResumeDuplicateDetectionController.java:L110 — @GetMapping({"/api/v1/admin/duplicate-cases/{caseId}/audit", "/api/admin/duplicate-cases/{caseId}/audit"})
- src/main/java/com/hyrrapp/modules/resumeintelligence/enrichment/controller/CandidateProfileEnrichmentController.java:L23 — @RequestMapping({"/api/v1/candidate-profile/enrichment", "/api/candidate-profile/enrichment"})
- src/main/java/com/hyrrapp/modules/resumeintelligence/enrichment/controller/CandidateProfileEnrichmentController.java:L29 — @PostMapping("/trigger")
- src/main/java/com/hyrrapp/modules/resumeintelligence/enrichment/controller/CandidateProfileEnrichmentController.java:L38 — @GetMapping("/latest")
- src/main/java/com/hyrrapp/modules/resumeintelligence/enrichment/controller/CandidateProfileEnrichmentController.java:L46 — @GetMapping("/{enrichmentId}")
- src/main/java/com/hyrrapp/modules/resumeintelligence/enrichment/controller/CandidateProfileEnrichmentController.java:L55 — @GetMapping("/history")
- src/main/java/com/hyrrapp/modules/resumeintelligence/enrichment/controller/CandidateProfileEnrichmentController.java:L63 — @GetMapping("/{enrichmentId}/changes")
- src/main/java/com/hyrrapp/modules/resumeintelligence/enrichment/controller/CandidateProfileEnrichmentController.java:L72 — @GetMapping("/conflicts")
- src/main/java/com/hyrrapp/modules/resumeintelligence/enrichment/controller/CandidateProfileEnrichmentController.java:L80 — @GetMapping("/conflicts/{conflictId}")
- src/main/java/com/hyrrapp/modules/resumeintelligence/enrichment/controller/CandidateProfileEnrichmentController.java:L89 — @PostMapping("/conflicts/{conflictId}/resolve")
- src/main/java/com/hyrrapp/modules/resumeintelligence/enrichment/controller/CandidateProfileEnrichmentController.java:L99 — @GetMapping("/summary")
- src/main/java/com/hyrrapp/modules/resumeintelligence/monitoring/controller/ResumeProcessingMonitoringController.java:L30 — @RequestMapping({"/api/v1/admin/resume-monitoring", "/api/admin/resume-monitoring"})
- src/main/java/com/hyrrapp/modules/resumeintelligence/monitoring/controller/ResumeProcessingMonitoringController.java:L37 — @GetMapping("/overview")
- src/main/java/com/hyrrapp/modules/resumeintelligence/monitoring/controller/ResumeProcessingMonitoringController.java:L46 — @GetMapping("/jobs")
- src/main/java/com/hyrrapp/modules/resumeintelligence/monitoring/controller/ResumeProcessingMonitoringController.java:L64 — @GetMapping("/jobs/{jobId}")
- src/main/java/com/hyrrapp/modules/resumeintelligence/monitoring/controller/ResumeProcessingMonitoringController.java:L74 — @GetMapping("/failures")
- src/main/java/com/hyrrapp/modules/resumeintelligence/monitoring/controller/ResumeProcessingMonitoringController.java:L83 — @PostMapping("/jobs/{jobId}/retry")
- src/main/java/com/hyrrapp/modules/resumeintelligence/monitoring/controller/ResumeProcessingMonitoringController.java:L94 — @GetMapping("/health")
- src/main/java/com/hyrrapp/modules/resumeintelligence/monitoring/controller/ResumeProcessingMonitoringController.java:L101 — @GetMapping("/activities")
- src/main/java/com/hyrrapp/modules/resumeintelligence/quota/controller/ResumeParsingQuotaController.java:L25 — @RequestMapping({"/api/v1/resume-parsing", "/api/resume-parsing"})
- src/main/java/com/hyrrapp/modules/resumeintelligence/quota/controller/ResumeParsingQuotaController.java:L31 — @GetMapping("/entitlement")
- src/main/java/com/hyrrapp/modules/resumeintelligence/quota/controller/ResumeParsingQuotaController.java:L39 — @GetMapping("/usage")
- src/main/java/com/hyrrapp/modules/resumeintelligence/quota/controller/ResumeParsingQuotaController.java:L47 — @GetMapping("/usage/history")
- src/main/java/com/hyrrapp/modules/resumeintelligence/quota/controller/ResumeParsingQuotaController.java:L56 — @GetMapping("/usage/{usageId}")
- src/main/java/com/hyrrapp/modules/resumeintelligence/quota/controller/ResumeParsingQuotaController.java:L65 — @PostMapping("/reserve")
- src/main/java/com/hyrrapp/modules/resumeintelligence/review/controller/ResumeReviewController.java:L22 — @RequestMapping({"/api/v1/resume-review", "/api/resume-review"})
- src/main/java/com/hyrrapp/modules/resumeintelligence/review/controller/ResumeReviewController.java:L28 — @PostMapping("/stages/create")
- src/main/java/com/hyrrapp/modules/resumeintelligence/review/controller/ResumeReviewController.java:L37 — @GetMapping("/{stagingId}")
- src/main/java/com/hyrrapp/modules/resumeintelligence/review/controller/ResumeReviewController.java:L46 — @GetMapping("/document/{documentId}")
- src/main/java/com/hyrrapp/modules/resumeintelligence/review/controller/ResumeReviewController.java:L55 — @GetMapping("/version/{versionId}")
- src/main/java/com/hyrrapp/modules/resumeintelligence/review/controller/ResumeReviewController.java:L64 — @GetMapping("/my-reviews")
- src/main/java/com/hyrrapp/modules/resumeintelligence/review/controller/ResumeReviewController.java:L72 — @PostMapping("/{stagingId}/start")
- src/main/java/com/hyrrapp/modules/resumeintelligence/review/controller/ResumeReviewController.java:L81 — @PutMapping("/{stagingId}/draft")
- src/main/java/com/hyrrapp/modules/resumeintelligence/review/controller/ResumeReviewController.java:L91 — @PostMapping("/{stagingId}/submit")
- src/main/java/com/hyrrapp/modules/resumeintelligence/review/controller/ResumeReviewController.java:L101 — @PostMapping("/{stagingId}/approve")
- src/main/java/com/hyrrapp/modules/resumeintelligence/review/controller/ResumeReviewController.java:L114 — @PostMapping("/{stagingId}/request-changes")
- src/main/java/com/hyrrapp/modules/resumeintelligence/review/controller/ResumeReviewController.java:L124 — @GetMapping("/{stagingId}/history")

Frontend candidates:

- frontend\app\admin\resume-intelligence\resume-intelligence.api.js
- frontend\app\admin\resume-intelligence\resume-intelligence.css
- frontend\app\admin\resume-intelligence\resume-intelligence.html
- frontend\app\admin\resume-intelligence\resume-intelligence.js
- frontend\app\user\resume-intelligence\resume-intelligence.api.js
- frontend\app\user\resume-intelligence\resume-intelligence.css
- frontend\app\user\resume-intelligence\resume-intelligence.html
- frontend\app\user\resume-intelligence\resume-intelligence.js
- frontend\tests\referral-resume-intelligence.test.mjs
- frontend\tests\resume-intelligence-candidate.test.mjs
- frontend\tests\resume-intelligence-readiness.test.mjs

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as resumeintelligence controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
