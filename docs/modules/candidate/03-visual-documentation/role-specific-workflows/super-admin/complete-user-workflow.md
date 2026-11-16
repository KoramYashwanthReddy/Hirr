# SUPER_ADMIN workflow in candidate

Mapping candidates:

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

Full workflow and failure/recovery paths are unverified.

```mermaid
flowchart TD
 A[Role caller] --> B[Security checks]
 B --> C[Controller mapping]
 C --> D[Operation detail requires method audit]
```
