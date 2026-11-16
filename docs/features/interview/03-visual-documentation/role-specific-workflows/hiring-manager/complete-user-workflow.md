# HIRING_MANAGER workflow in interview

Mapping candidates:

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

Full workflow and failure/recovery paths are unverified.

```mermaid
flowchart TD
 A[Role caller] --> B[Security checks]
 B --> C[Controller mapping]
 C --> D[Operation detail requires method audit]
```
