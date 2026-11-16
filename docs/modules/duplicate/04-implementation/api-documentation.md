# duplicate mapping source index

Mapping source lines 8, not unique endpoint count.

- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L40 — @PostMapping({"/api/v1/candidates/{candidateId}/duplicate-checks", "/api/candidates/{candidateId}/duplicate-checks"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L58 — @GetMapping({"/api/v1/candidates/{candidateId}/duplicate-checks", "/api/candidates/{candidateId}/duplicate-checks"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L82 — @PostMapping({"/api/v1/applications/duplicate-checks", "/api/applications/duplicate-checks"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L98 — @PostMapping({"/api/v1/resumes/{resumeId}/duplicate-checks", "/api/resumes/{resumeId}/duplicate-checks"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L120 — @GetMapping({"/api/v1/duplicate-findings/{findingId}", "/api/duplicate-findings/{findingId}"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L136 — @GetMapping({"/api/v1/companies/{companyId}/duplicate-detections", "/api/companies/{companyId}/duplicate-detections"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L159 — @PostMapping({"/api/v1/referrals/{referralId}/duplicate-checks", "/api/referrals/{referralId}/duplicate-checks"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L171 — @GetMapping({"/api/v1/referrals/{referralId}/duplicate-checks", "/api/referrals/{referralId}/duplicate-checks"})

DTO candidates:

- src/main/java/com/hyrrapp/modules/duplicate/dto/ApplicationDuplicateCheckRequest.java
- src/main/java/com/hyrrapp/modules/duplicate/dto/CandidateDuplicateCheckRequest.java
- src/main/java/com/hyrrapp/modules/duplicate/dto/CompanyDuplicateOverviewDto.java
- src/main/java/com/hyrrapp/modules/duplicate/dto/DuplicateDetectionCaseDto.java
- src/main/java/com/hyrrapp/modules/duplicate/dto/DuplicateDetectionSummaryDto.java
- src/main/java/com/hyrrapp/modules/duplicate/dto/DuplicateFindingDto.java
- src/main/java/com/hyrrapp/modules/duplicate/dto/DuplicateMatchDto.java
- src/main/java/com/hyrrapp/modules/duplicate/dto/ResumeDuplicateCheckRequest.java
