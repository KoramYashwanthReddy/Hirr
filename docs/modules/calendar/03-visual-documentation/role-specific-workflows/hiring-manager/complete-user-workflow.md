# HIRING_MANAGER workflow in calendar

Mapping candidates:

- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAdminController.java:L20 — @RequestMapping("/api/v1/calendar/admin")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAdminController.java:L26 — @GetMapping("/analytics")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAdminController.java:L41 — @GetMapping("/audit-logs")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAdminController.java:L51 — @GetMapping("/audit-logs/{id}")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAdminController.java:L61 — @GetMapping("/health")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAdminController.java:L71 — @GetMapping("/export/analytics")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAdminController.java:L90 — @GetMapping("/export/audit-logs")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAnalyticsController.java:L21 — @RequestMapping({"/api/v1/calendar/analytics", "/api/calendar/analytics"})
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAnalyticsController.java:L27 — @GetMapping({"/overview", "/summary"})
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAnalyticsController.java:L37 — @GetMapping("/trends")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAnalyticsController.java:L47 — @GetMapping("/workload")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAnalyticsController.java:L57 — @GetMapping("/efficiency")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAnalyticsController.java:L67 — @GetMapping("/operations")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAnalyticsController.java:L77 — @GetMapping("/reports")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAnalyticsController.java:L87 — @GetMapping("/export")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAnalyticsController.java:L102 — @GetMapping("/metadata")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAutomationController.java:L25 — @RequestMapping({"/api/v1/calendar/automations", "/api/calendar/automations"})
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAutomationController.java:L31 — @GetMapping("/rules")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAutomationController.java:L41 — @GetMapping("/rules/{id}")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAutomationController.java:L50 — @PostMapping("/rules")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAutomationController.java:L60 — @PutMapping("/rules/{id}")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAutomationController.java:L70 — @PatchMapping("/rules/{id}/toggle")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAutomationController.java:L79 — @DeleteMapping("/rules/{id}")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAutomationController.java:L88 — @PostMapping("/rules/validate")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAutomationController.java:L96 — @PostMapping("/rules/preview")

Full workflow and failure/recovery paths are unverified.

```mermaid
flowchart TD
 A[Role caller] --> B[Security checks]
 B --> C[Controller mapping]
 C --> D[Operation detail requires method audit]
```
