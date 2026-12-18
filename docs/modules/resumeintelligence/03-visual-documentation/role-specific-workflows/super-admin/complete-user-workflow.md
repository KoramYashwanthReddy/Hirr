# SUPER_ADMIN workflow in resumeintelligence

Mapping candidates:

- src/main/java/com/hyrrapp/modules/resumeintelligence/alignment/controller/ResumeJobAlignmentController.java:L32 — @GetMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/resumeintelligence/alignment/controller/ResumeJobAlignmentController.java:L46 — @PostMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/resumeintelligence/alignment/controller/ResumeJobAlignmentController.java:L62 — @GetMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/resumeintelligence/alignment/controller/ResumeJobAlignmentController.java:L77 — @GetMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/resumeintelligence/candidate/controller/CandidateResumeIntelligenceController.java:L25 — @RequestMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/resumeintelligence/candidate/controller/CandidateResumeIntelligenceController.java:L33 — @GetMapping("/dashboard")
- src/main/java/com/hyrrapp/modules/resumeintelligence/candidate/controller/CandidateResumeIntelligenceController.java:L41 — @GetMapping("/resumes/{documentId}")
- src/main/java/com/hyrrapp/modules/resumeintelligence/candidate/controller/CandidateResumeIntelligenceController.java:L50 — @PostMapping("/resumes/{documentId}/retry")
- src/main/java/com/hyrrapp/modules/resumeintelligence/candidate/controller/CandidateResumeIntelligenceController.java:L59 — @PostMapping("/resumes/{documentId}/stages/create")
- src/main/java/com/hyrrapp/modules/resumeintelligence/candidate/controller/CandidateResumeIntelligenceController.java:L72 — @PutMapping("/staging/{stagingId}/draft")
- src/main/java/com/hyrrapp/modules/resumeintelligence/candidate/controller/CandidateResumeIntelligenceController.java:L86 — @PostMapping("/staging/{stagingId}/submit")
- src/main/java/com/hyrrapp/modules/resumeintelligence/candidate/controller/CandidateResumeIntelligenceController.java:L100 — @PostMapping("/staging/{stagingId}/approve")
- src/main/java/com/hyrrapp/modules/resumeintelligence/comparison/controller/ResumeVersionComparisonController.java:L21 — @RequestMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/resumeintelligence/comparison/controller/ResumeVersionComparisonController.java:L28 — @GetMapping("/resumes/{documentId}/versions")
- src/main/java/com/hyrrapp/modules/resumeintelligence/comparison/controller/ResumeVersionComparisonController.java:L37 — @PostMapping("/resumes/{documentId}/compare")
- src/main/java/com/hyrrapp/modules/resumeintelligence/comparison/controller/ResumeVersionComparisonController.java:L49 — @GetMapping("/resumes/{documentId}/compare")
- src/main/java/com/hyrrapp/modules/resumeintelligence/controller/ResumeIntelligenceAdminController.java:L28 — @RequestMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/resumeintelligence/controller/ResumeIntelligenceAdminController.java:L35 — @GetMapping("/readiness")
- src/main/java/com/hyrrapp/modules/resumeintelligence/controller/ResumeIntelligenceAdminController.java:L42 — @GetMapping("/components")
- src/main/java/com/hyrrapp/modules/resumeintelligence/controller/ResumeIntelligenceAdminController.java:L49 — @GetMapping("/modules")
- src/main/java/com/hyrrapp/modules/resumeintelligence/controller/ResumeIntelligenceAdminController.java:L56 — @GetMapping("/risks")
- src/main/java/com/hyrrapp/modules/resumeintelligence/controller/ResumeIntelligenceAdminController.java:L63 — @GetMapping("/diagnostics")
- src/main/java/com/hyrrapp/modules/resumeintelligence/controller/ResumeIntelligenceAdminController.java:L70 — @PostMapping("/verify")
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/controller/ResumeDuplicateDetectionController.java:L36 — @PostMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/controller/ResumeDuplicateDetectionController.java:L47 — @GetMapping("[api-route-redacted]")

Full workflow and failure/recovery paths are unverified.

```mermaid
flowchart TD
 A[Role caller] --> B[Security checks]
 B --> C[Controller mapping]
 C --> D[Operation detail requires method audit]
```
