# hiringmanager frontend/backend evidence

Mapping declarations:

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
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L507 — @PutMapping("/applications/{id}/decision")
- src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java:L532 — @GetMapping("/applications/{id}/evaluations")

Frontend candidates:

- frontend\app\hiring-manager\api.js
- frontend\app\hiring-manager\calendar\index.html
- frontend\app\hiring-manager\candidates\candidates.js
- frontend\app\hiring-manager\candidates\index.html
- frontend\app\hiring-manager\dashboard\index.html
- frontend\app\hiring-manager\decisions\decisions.api.js
- frontend\app\hiring-manager\decisions\decisions.js
- frontend\app\hiring-manager\decisions\index.html
- frontend\app\hiring-manager\index.html
- frontend\app\hiring-manager\interviews\index.html
- frontend\app\hiring-manager\jobs\index.html
- frontend\app\hiring-manager\jobs\jobs.css
- frontend\app\hiring-manager\jobs\jobs.js
- frontend\app\hiring-manager\notifications\index.html
- frontend\app\hiring-manager\profile\profile.api.js
- frontend\app\hiring-manager\profile\profile.css
- frontend\app\hiring-manager\profile\profile.html
- frontend\app\hiring-manager\profile\profile.js
- frontend\app\hiring-manager\reports\index.html
- frontend\app\hiring-manager\script.js

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as hiringmanager controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
