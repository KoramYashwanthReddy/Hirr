# interviewer frontend/backend evidence

Mapping declarations:

- src/main/java/com/hyrrapp/modules/interviewer/controller/InterviewerController.java:L47 — @RequestMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/interviewer/controller/InterviewerController.java:L85 — @GetMapping("/dashboard")
- src/main/java/com/hyrrapp/modules/interviewer/controller/InterviewerController.java:L194 — @GetMapping("/sidebar-summary")
- src/main/java/com/hyrrapp/modules/interviewer/controller/InterviewerController.java:L231 — @GetMapping("/interviews")
- src/main/java/com/hyrrapp/modules/interviewer/controller/InterviewerController.java:L301 — @GetMapping("/interviews/{id}")
- src/main/java/com/hyrrapp/modules/interviewer/controller/InterviewerController.java:L322 — @GetMapping("/interviews/{id}/job")
- src/main/java/com/hyrrapp/modules/interviewer/controller/InterviewerController.java:L336 — @GetMapping("/candidates")
- src/main/java/com/hyrrapp/modules/interviewer/controller/InterviewerController.java:L356 — @GetMapping("/candidates/{id}")
- src/main/java/com/hyrrapp/modules/interviewer/controller/InterviewerController.java:L370 — @GetMapping("/evaluations")
- src/main/java/com/hyrrapp/modules/interviewer/controller/InterviewerController.java:L384 — @PostMapping("/interviews/{id}/evaluation")
- src/main/java/com/hyrrapp/modules/interviewer/controller/InterviewerController.java:L451 — @PostMapping("/evaluations/{id}/draft")
- src/main/java/com/hyrrapp/modules/interviewer/controller/InterviewerController.java:L466 — @GetMapping("/evaluations/{id}/draft")
- src/main/java/com/hyrrapp/modules/interviewer/controller/InterviewerController.java:L480 — @GetMapping("/interviews/{id}/evaluation")
- src/main/java/com/hyrrapp/modules/interviewer/controller/InterviewerController.java:L521 — @PostMapping("/interviews/{id}/notes")
- src/main/java/com/hyrrapp/modules/interviewer/controller/InterviewerController.java:L536 — @GetMapping("/interviews/{id}/notes")
- src/main/java/com/hyrrapp/modules/interviewer/controller/InterviewerController.java:L550 — @GetMapping("/interviews/{id}/prep-dossier")
- src/main/java/com/hyrrapp/modules/interviewer/controller/InterviewerController.java:L559 — @PatchMapping("/interviews/{id}/checklist")
- src/main/java/com/hyrrapp/modules/interviewer/controller/InterviewerController.java:L569 — @PostMapping("/evaluations/{id}/submit")
- src/main/java/com/hyrrapp/modules/interviewer/controller/InterviewerController.java:L578 — @GetMapping("/evaluations/{id}")

Frontend candidates:

- frontend\app\interviewer\api.js
- frontend\app\interviewer\calendar\calendar.api.js
- frontend\app\interviewer\calendar\calendar.css
- frontend\app\interviewer\calendar\calendar.html
- frontend\app\interviewer\calendar\calendar.js
- frontend\app\interviewer\candidate-profile\candidate-profile.api.js
- frontend\app\interviewer\candidate-profile\candidate-profile.css
- frontend\app\interviewer\candidate-profile\candidate-profile.html
- frontend\app\interviewer\candidate-profile\candidate-profile.js
- frontend\app\interviewer\candidates\candidates.api.js
- frontend\app\interviewer\candidates\candidates.css
- frontend\app\interviewer\candidates\candidates.html
- frontend\app\interviewer\candidates\candidates.js
- frontend\app\interviewer\dashboard\dashboard.api.js
- frontend\app\interviewer\dashboard\dashboard.css
- frontend\app\interviewer\dashboard\dashboard.html
- frontend\app\interviewer\dashboard\dashboard.js
- frontend\app\interviewer\dashboard\index.html
- frontend\app\interviewer\evaluation-form\evaluation-form.api.js
- frontend\app\interviewer\evaluation-form\evaluation-form.css

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as interviewer controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
