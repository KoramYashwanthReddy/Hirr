# COMPANY_OWNER workflow in recruiter

Mapping candidates:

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

Full workflow and failure/recovery paths are unverified.

```mermaid
flowchart TD
 A[Role caller] --> B[Security checks]
 B --> C[Controller mapping]
 C --> D[Operation detail requires method audit]
```
