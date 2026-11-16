# interview frontend/backend evidence

Mapping declarations:

- src/main/java/com/hyrrapp/modules/interview/controller/AdminInterviewController.java:L15 — @RequestMapping({"/api/admin/interviews", "/api/app/admin/interviews"})
- src/main/java/com/hyrrapp/modules/interview/controller/AdminInterviewController.java:L21 — @GetMapping
- src/main/java/com/hyrrapp/modules/interview/controller/AdminInterviewController.java:L27 — @GetMapping("/summary")
- src/main/java/com/hyrrapp/modules/interview/controller/AdminInterviewController.java:L33 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/interview/controller/CandidateInterviewScheduleController.java:L19 — @RequestMapping({"/api/candidate/interviews", "/api/v1/candidate/interviews"})
- src/main/java/com/hyrrapp/modules/interview/controller/CandidateInterviewScheduleController.java:L36 — @GetMapping("/{interviewId}")
- src/main/java/com/hyrrapp/modules/interview/controller/CandidateInterviewScheduleController.java:L46 — @GetMapping("/applications/{applicationId}")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L39 — @GetMapping("/api/interviews")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L47 — @GetMapping("/api/interviews/summary")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L54 — @GetMapping("/api/interviews/schedulable-applications")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L61 — @PostMapping("/api/interviews/generate-meeting-link")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L68 — @PostMapping("/api/interviews")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L78 — @PostMapping("/api/applications/{applicationId}/interviews")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L89 — @GetMapping("/api/applications/{applicationId}/interviews")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L97 — @GetMapping("/api/interviews/{id}")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L105 — @PatchMapping("/api/interviews/{id}")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L114 — @PostMapping("/api/interviews/{id}/reschedule")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L123 — @PostMapping("/api/interviews/{id}/cancel")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L131 — @PostMapping("/api/interviews/{id}/complete")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L139 — @PostMapping("/api/interviews/{id}/no-show")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L147 — @GetMapping("/api/interviews/{id}/status-history")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L155 — @PostMapping("/api/interviews/{id}/evaluations")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L164 — @GetMapping("/api/interviews/{id}/evaluations")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewPlanningController.java:L28 — @RequestMapping({"/api/recruitment/interviews", "/api/v1/recruitment/interviews"})
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewPlanningController.java:L74 — @PostMapping("/plans")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewPlanningController.java:L85 — @GetMapping("/plans/{id}")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewPlanningController.java:L95 — @GetMapping("/plans")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewPlanningController.java:L105 — @PostMapping("/plans/{id}/activate")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewPlanningController.java:L115 — @PostMapping("/plans/{id}/archive")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewPlanningController.java:L125 — @PostMapping("/plans/{id}/rounds")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewPlanningController.java:L136 — @PutMapping("/plans/{id}/rounds/{roundId}")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewPlanningController.java:L148 — @DeleteMapping("/plans/{id}/rounds/{roundId}")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewPlanningController.java:L159 — @PutMapping("/plans/{id}/rounds/reorder")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewPlanningController.java:L170 — @PostMapping("/applications/{applicationId}/plan-interview")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewPlanningController.java:L182 — @PostMapping("/{interviewId}/assign")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewPlanningController.java:L194 — @PutMapping("/{interviewId}/reassign/{assignmentId}")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewPlanningController.java:L207 — @DeleteMapping("/{interviewId}/assignments/{assignmentId}")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewPlanningController.java:L220 — @GetMapping("/{interviewId}/assignments")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewPlanningController.java:L230 — @GetMapping("/eligible-interviewers")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewSchedulingController.java:L34 — @RequestMapping({"/api/recruitment/interviews/scheduling", "/api/v1/recruitment/interviews/scheduling"})
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewSchedulingController.java:L76 — @PostMapping("/conflicts/check")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewSchedulingController.java:L86 — @PostMapping("/{interviewId}/schedule")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewSchedulingController.java:L97 — @PostMapping("/{interviewId}/reschedule")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewSchedulingController.java:L108 — @PostMapping("/{interviewId}/cancel")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewSchedulingController.java:L119 — @GetMapping("/{interviewId}/schedule")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewSchedulingController.java:L130 — @PostMapping("/{interviewId}/available-slots")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewSchedulingController.java:L141 — @GetMapping("/interviewers/{interviewerId}/availability")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewSchedulingController.java:L153 — @PutMapping("/interviewers/{interviewerId}/working-hours")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewSchedulingController.java:L164 — @PostMapping("/interviewers/{interviewerId}/exceptions")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewSchedulingController.java:L175 — @DeleteMapping("/interviewers/{interviewerId}/exceptions/{exceptionId}")

Frontend candidates:

- frontend\app\admin\interviews\api.js
- frontend\app\admin\interviews\index.html
- frontend\app\admin\interviews\script.js
- frontend\app\admin\interviews\style.css
- frontend\app\company-admin\interviews\index.html
- frontend\app\company-admin\interviews\interviews.api.js
- frontend\app\company-admin\interviews\interviews.css
- frontend\app\company-admin\interviews\interviews.js
- frontend\app\company-owner\recruitment\interviews\interviews.api.js
- frontend\app\company-owner\recruitment\interviews\interviews.css
- frontend\app\company-owner\recruitment\interviews\interviews.html
- frontend\app\company-owner\recruitment\interviews\interviews.js
- frontend\app\hiring-manager\interviews\index.html
- frontend\app\interviewer\api.js
- frontend\app\interviewer\calendar\calendar.api.js
- frontend\app\interviewer\calendar\calendar.css
- frontend\app\interviewer\calendar\calendar.html
- frontend\app\interviewer\calendar\calendar.js
- frontend\app\interviewer\candidate-profile\candidate-profile.api.js
- frontend\app\interviewer\candidate-profile\candidate-profile.css

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as interview controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
