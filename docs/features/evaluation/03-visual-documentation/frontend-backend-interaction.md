# evaluation frontend/backend evidence

Mapping declarations:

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

Frontend candidates:

- frontend\app\interviewer\evaluation-form\evaluation-form.api.js
- frontend\app\interviewer\evaluation-form\evaluation-form.css
- frontend\app\interviewer\evaluation-form\evaluation-form.html
- frontend\app\interviewer\evaluation-form\evaluation-form.js
- frontend\app\interviewer\evaluations\evaluations.api.js
- frontend\app\interviewer\evaluations\evaluations.css
- frontend\app\interviewer\evaluations\evaluations.html
- frontend\app\interviewer\evaluations\evaluations.js
- frontend\app\recruiter\interview-evaluation.api.js
- frontend\tests\module70-comparison-evaluation.test.mjs
- frontend\tests\module85-ai-evaluation-governance.test.mjs

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as evaluation controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
