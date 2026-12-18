# recruiter frontend/backend evidence

Mapping declarations:

- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L60 — @RequestMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L152 — @GetMapping("/dashboard")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L188 — @GetMapping("/jobs")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L215 — @PostMapping("/jobs")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L264 — @GetMapping("/jobs/{id}")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L279 — @PutMapping("/jobs/{id}")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L330 — @PatchMapping("/jobs/{id}/status")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L348 — @PostMapping("/jobs/{id}/submit-approval")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L368 — @PostMapping("/jobs/{id}/approve")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L402 — @PostMapping("/jobs/{id}/reject")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L435 — @PostMapping("/jobs/{id}/pause")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L453 — @PostMapping("/jobs/{id}/resume")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L473 — @PostMapping("/jobs/{id}/close")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L494 — @PostMapping("/jobs/{id}/reopen")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L514 — @PostMapping("/jobs/{id}/duplicate")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L559 — @GetMapping("/jobs/{id}/activity")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L620 — @GetMapping("/team")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L644 — @GetMapping("/applications/legacy")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L685 — @PutMapping("/applications/{id}/status")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L702 — @GetMapping("/pipeline")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L747 — @GetMapping("/interviews")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L801 — @GetMapping("/interviewers/available")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L830 — @GetMapping("/interviews/{id}")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L847 — @PostMapping({"/interviews", "/interviews/schedule"})
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L1045 — @PostMapping("/interviews/{id}/reschedule")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L1103 — @PostMapping("/interviews/{id}/cancel")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L1148 — @PostMapping("/interviews/{id}/complete")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L1211 — @GetMapping("/sidebar-stats")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L1249 — @GetMapping("/tasks")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L1270 — @PostMapping("/tasks")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L1286 — @PatchMapping("/tasks/{taskId}/complete")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L1308 — @GetMapping("/candidates/{candidateId}")

Frontend candidates:

- frontend\app\recruiter\analytics\analytics.api.js
- frontend\app\recruiter\analytics\analytics.css
- frontend\app\recruiter\analytics\analytics.html
- frontend\app\recruiter\analytics\analytics.js
- frontend\app\recruiter\api.js
- frontend\app\recruiter\application-details\application-details.api.js
- frontend\app\recruiter\application-details\application-details.css
- frontend\app\recruiter\application-details\application-details.html
- frontend\app\recruiter\application-details\application-details.js
- frontend\app\recruiter\applications\applications.api.js
- frontend\app\recruiter\applications\applications.css
- frontend\app\recruiter\applications\applications.html
- frontend\app\recruiter\applications\applications.js
- frontend\app\recruiter\calendar\calendar.api.js
- frontend\app\recruiter\calendar\calendar.css
- frontend\app\recruiter\calendar\calendar.html
- frontend\app\recruiter\calendar\calendar.js
- frontend\app\recruiter\calendar-sync.api.js
- frontend\app\recruiter\calibration\calibration.api.js
- frontend\app\recruiter\calibration\calibration.css

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as recruiter controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
