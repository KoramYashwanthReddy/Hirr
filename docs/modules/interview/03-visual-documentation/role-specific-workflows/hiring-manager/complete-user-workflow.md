# HIRING_MANAGER workflow in interview

Mapping candidates:

- src/main/java/com/hyrrapp/modules/interview/controller/AdminInterviewController.java:L15 — @RequestMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/interview/controller/AdminInterviewController.java:L21 — @GetMapping
- src/main/java/com/hyrrapp/modules/interview/controller/AdminInterviewController.java:L27 — @GetMapping("/summary")
- src/main/java/com/hyrrapp/modules/interview/controller/AdminInterviewController.java:L33 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/interview/controller/CandidateInterviewScheduleController.java:L19 — @RequestMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/interview/controller/CandidateInterviewScheduleController.java:L36 — @GetMapping("/{interviewId}")
- src/main/java/com/hyrrapp/modules/interview/controller/CandidateInterviewScheduleController.java:L46 — @GetMapping("/applications/{applicationId}")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L39 — @GetMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L47 — @GetMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L54 — @GetMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L61 — @PostMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L68 — @PostMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L78 — @PostMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L89 — @GetMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L97 — @GetMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L105 — @PatchMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L114 — @PostMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L123 — @PostMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L131 — @PostMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L139 — @PostMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L147 — @GetMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L155 — @PostMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java:L164 — @GetMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewPlanningController.java:L28 — @RequestMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/interview/controller/InterviewPlanningController.java:L74 — @PostMapping("/plans")

Full workflow and failure/recovery paths are unverified.

```mermaid
flowchart TD
 A[Role caller] --> B[Security checks]
 B --> C[Controller mapping]
 C --> D[Operation detail requires method audit]
```
