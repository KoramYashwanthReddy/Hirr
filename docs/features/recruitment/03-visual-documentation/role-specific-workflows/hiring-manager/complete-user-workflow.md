# HIRING_MANAGER workflow in recruitment

Mapping candidates:

- src/main/java/com/hyrrapp/modules/recruitment/analytics/controller/RecruitmentAnalyticsController.java:L93 — @GetMapping("/api/v1/recruitment/analytics/funnel")
- src/main/java/com/hyrrapp/modules/recruitment/analytics/controller/RecruitmentAnalyticsController.java:L111 — @GetMapping("/api/v1/recruitment/analytics/offers")
- src/main/java/com/hyrrapp/modules/recruitment/analytics/controller/RecruitmentAnalyticsController.java:L125 — @GetMapping("/api/v1/recruitment/analytics/interviews")
- src/main/java/com/hyrrapp/modules/recruitment/analytics/controller/RecruitmentAnalyticsController.java:L143 — @GetMapping("/api/v1/recruitment/analytics/durations")
- src/main/java/com/hyrrapp/modules/recruitment/analytics/controller/RecruitmentAnalyticsController.java:L156 — @GetMapping("/api/v1/recruitment/analytics/operations")
- src/main/java/com/hyrrapp/modules/recruitment/analytics/controller/RecruitmentAnalyticsController.java:L167 — @GetMapping("/api/v1/recruitment/analytics/export")
- src/main/java/com/hyrrapp/modules/recruitment/analytics/controller/RecruitmentAnalyticsController.java:L194 — @PostMapping("/api/v1/recruitment/analytics/reconcile")
- src/main/java/com/hyrrapp/modules/recruitment/analytics/controller/RecruitmentAnalyticsController.java:L209 — @GetMapping("/api/recruiter/analytics")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L25 — @RequestMapping("/api/v1/recruiter/calibration")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L50 — @GetMapping("/workspaces")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L60 — @GetMapping("/workspaces/{workspaceId}")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L74 — @GetMapping("/workspaces/{workspaceId}/reviewers")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L84 — @GetMapping("/workspaces/{workspaceId}/scorecard-matrix")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L98 — @GetMapping("/workspaces/{workspaceId}/topics")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L108 — @PostMapping("/workspaces/{workspaceId}/topics")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L120 — @PostMapping("/topics/{topicId}/resolve")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L131 — @PostMapping("/topics/{topicId}/comments")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L147 — @GetMapping("/workspaces/{workspaceId}/actions")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L157 — @PostMapping("/workspaces/{workspaceId}/actions")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L169 — @PostMapping("/actions/{actionItemId}/resolve")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L184 — @PostMapping("/workspaces/{workspaceId}/consensus")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L195 — @GetMapping("/workspaces/{workspaceId}/consensus-history")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L209 — @GetMapping("/workspaces/{workspaceId}/readiness")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L219 — @PostMapping("/workspaces/{workspaceId}/official-decision")
- src/main/java/com/hyrrapp/modules/recruitment/compensation/controller/SalaryComparisonController.java:L24 — @RequestMapping({"/api/v1/salary-transparency", "/api/candidate/salary-transparency", "/api/v1/candidate/salary-transparency"})

Full workflow and failure/recovery paths are unverified.

```mermaid
flowchart TD
 A[Role caller] --> B[Security checks]
 B --> C[Controller mapping]
 C --> D[Operation detail requires method audit]
```
