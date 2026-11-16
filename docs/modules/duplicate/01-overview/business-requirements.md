# Business requirement evidence: duplicate

No authoritative product requirements were verified. Controller mappings below are implementation evidence, not business intent.

- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L40 — @PostMapping({"/api/v1/candidates/{candidateId}/duplicate-checks", "/api/candidates/{candidateId}/duplicate-checks"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L58 — @GetMapping({"/api/v1/candidates/{candidateId}/duplicate-checks", "/api/candidates/{candidateId}/duplicate-checks"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L82 — @PostMapping({"/api/v1/applications/duplicate-checks", "/api/applications/duplicate-checks"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L98 — @PostMapping({"/api/v1/resumes/{resumeId}/duplicate-checks", "/api/resumes/{resumeId}/duplicate-checks"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L120 — @GetMapping({"/api/v1/duplicate-findings/{findingId}", "/api/duplicate-findings/{findingId}"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L136 — @GetMapping({"/api/v1/companies/{companyId}/duplicate-detections", "/api/companies/{companyId}/duplicate-detections"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L159 — @PostMapping({"/api/v1/referrals/{referralId}/duplicate-checks", "/api/referrals/{referralId}/duplicate-checks"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L171 — @GetMapping({"/api/v1/referrals/{referralId}/duplicate-checks", "/api/referrals/{referralId}/duplicate-checks"})
