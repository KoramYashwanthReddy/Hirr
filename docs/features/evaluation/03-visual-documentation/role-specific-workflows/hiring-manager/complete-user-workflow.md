# HIRING_MANAGER workflow in evaluation

Mapping candidates:

- src/main/java/com/hyrrapp/modules/evaluation/controller/InterviewEvaluationController.java:L21 — @RequestMapping("/api/v1/interviews/{interviewId}/evaluations")
- src/main/java/com/hyrrapp/modules/evaluation/controller/InterviewEvaluationController.java:L30 — @GetMapping("/scorecard")
- src/main/java/com/hyrrapp/modules/evaluation/controller/InterviewEvaluationController.java:L40 — @GetMapping("/my")
- src/main/java/com/hyrrapp/modules/evaluation/controller/InterviewEvaluationController.java:L50 — @PostMapping("/draft")
- src/main/java/com/hyrrapp/modules/evaluation/controller/InterviewEvaluationController.java:L61 — @PostMapping("/submit")
- src/main/java/com/hyrrapp/modules/evaluation/controller/InterviewEvaluationController.java:L72 — @PostMapping("/{interviewerId}/reopen")
- src/main/java/com/hyrrapp/modules/evaluation/controller/InterviewEvaluationController.java:L84 — @GetMapping("/completeness")
- src/main/java/com/hyrrapp/modules/evaluation/controller/InterviewEvaluationController.java:L94 — @GetMapping("/summary")
- src/main/java/com/hyrrapp/modules/evaluation/controller/InterviewEvaluationController.java:L104 — @GetMapping
- src/main/java/com/hyrrapp/modules/evaluation/controller/RecruiterFeedbackController.java:L29 — @RequestMapping({"/api/recruiter/feedback", "/api/v1/recruiter/feedback"})
- src/main/java/com/hyrrapp/modules/evaluation/controller/RecruiterFeedbackController.java:L40 — @GetMapping
- src/main/java/com/hyrrapp/modules/evaluation/controller/RecruiterFeedbackController.java:L51 — @PostMapping("/{interviewId}/remind")
- src/main/java/com/hyrrapp/modules/evaluation/controller/RecruiterFeedbackController.java:L63 — @GetMapping("/applications/{applicationId}/consolidated")
- src/main/java/com/hyrrapp/modules/evaluation/controller/ScorecardController.java:L30 — @RequestMapping("/api/v1/scorecards")
- src/main/java/com/hyrrapp/modules/evaluation/controller/ScorecardController.java:L40 — @PostMapping
- src/main/java/com/hyrrapp/modules/evaluation/controller/ScorecardController.java:L52 — @PutMapping("/{id}")
- src/main/java/com/hyrrapp/modules/evaluation/controller/ScorecardController.java:L65 — @PostMapping("/{id}/publish")
- src/main/java/com/hyrrapp/modules/evaluation/controller/ScorecardController.java:L77 — @PostMapping("/{id}/archive")
- src/main/java/com/hyrrapp/modules/evaluation/controller/ScorecardController.java:L89 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/evaluation/controller/ScorecardController.java:L100 — @GetMapping

Full workflow and failure/recovery paths are unverified.

```mermaid
flowchart TD
 A[Role caller] --> B[Security checks]
 B --> C[Controller mapping]
 C --> D[Operation detail requires method audit]
```
