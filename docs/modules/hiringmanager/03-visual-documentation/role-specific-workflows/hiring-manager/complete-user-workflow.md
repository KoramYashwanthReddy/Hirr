# HIRING_MANAGER workflow in hiringmanager

Mapping candidates:

- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L44 — @RequestMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L104 — @GetMapping("/dashboard")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L118 — @GetMapping("/positions")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L141 — @GetMapping("/requisitions")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L164 — @GetMapping("/requisitions/{id}")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L178 — @PostMapping("/requisitions")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L192 — @PutMapping("/requisitions/{id}")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L207 — @PostMapping("/requisitions/{id}/submit")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L223 — @PostMapping("/requisitions/{id}/resubmit")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L238 — @PostMapping("/requisitions/{id}/review")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L254 — @PostMapping("/requisitions/{id}/approve")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L271 — @PostMapping("/requisitions/{id}/reject")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L288 — @PostMapping("/requisitions/{id}/request-changes")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L305 — @PostMapping("/requisitions/{id}/cancel")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L322 — @PostMapping("/requisitions/{id}/convert-job")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L337 — @GetMapping("/requisitions/{id}/activity")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L355 — @GetMapping("/requisitions/{id}/approval-stages")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L369 — @PostMapping("/requisitions/{id}/approval-stages/{stageOrder}/approve")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L386 — @PostMapping("/requisitions/{id}/approval-stages/{stageOrder}/reject")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L403 — @PostMapping("/requisitions/{id}/approval-stages/{stageOrder}/request-changes")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L420 — @GetMapping("/requisitions/{id}/headcount-summary")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L434 — @PostMapping("/requisitions/{id}/close")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L450 — @GetMapping("/requisitions/workflows/templates")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L463 — @PostMapping("/requisitions/workflows/templates")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L479 — @GetMapping("/applications")

Full workflow and failure/recovery paths are unverified.

```mermaid
flowchart TD
 A[Role caller] --> B[Security checks]
 B --> C[Controller mapping]
 C --> D[Operation detail requires method audit]
```
