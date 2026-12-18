# duplicate mapping source index

Mapping source lines 8, not unique endpoint count.

- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L40 — @PostMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L58 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L82 — @PostMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L98 — @PostMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L120 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L136 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L159 — @PostMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L171 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})

DTO candidates:

- src/main/java/com/hyrrapp/modules/duplicate/dto/ApplicationDuplicateCheckRequest.java
- src/main/java/com/hyrrapp/modules/duplicate/dto/CandidateDuplicateCheckRequest.java
- src/main/java/com/hyrrapp/modules/duplicate/dto/CompanyDuplicateOverviewDto.java
- src/main/java/com/hyrrapp/modules/duplicate/dto/DuplicateDetectionCaseDto.java
- src/main/java/com/hyrrapp/modules/duplicate/dto/DuplicateDetectionSummaryDto.java
- src/main/java/com/hyrrapp/modules/duplicate/dto/DuplicateFindingDto.java
- src/main/java/com/hyrrapp/modules/duplicate/dto/DuplicateMatchDto.java
- src/main/java/com/hyrrapp/modules/duplicate/dto/ResumeDuplicateCheckRequest.java
