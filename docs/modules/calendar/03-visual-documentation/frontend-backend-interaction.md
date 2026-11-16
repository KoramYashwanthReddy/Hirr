# calendar frontend/backend evidence

Mapping declarations:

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
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAutomationController.java:L104 — @GetMapping("/executions")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAutomationController.java:L123 — @PostMapping("/executions/{id}/retry")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAutomationController.java:L132 — @PostMapping("/executions/{id}/cancel")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAutomationController.java:L141 — @GetMapping("/summary")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAutomationController.java:L150 — @GetMapping("/catalog")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAvailabilityController.java:L19 — @RequestMapping("/api/v1/availability")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAvailabilityController.java:L25 — @GetMapping("/working-hours")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAvailabilityController.java:L33 — @GetMapping("/working-hours/{userId}")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAvailabilityController.java:L42 — @PutMapping("/working-hours")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAvailabilityController.java:L51 — @PutMapping("/working-hours/{userId}")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAvailabilityController.java:L61 — @GetMapping("/exceptions")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAvailabilityController.java:L71 — @GetMapping("/exceptions/{userId}")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAvailabilityController.java:L82 — @PostMapping("/exceptions")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAvailabilityController.java:L92 — @PostMapping("/exceptions/{userId}")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAvailabilityController.java:L103 — @DeleteMapping("/exceptions/{exceptionId}")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAvailabilityController.java:L112 — @PostMapping("/conflicts/check")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAvailabilityController.java:L121 — @PostMapping("/query")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAvailabilityController.java:L130 — @PostMapping("/slots/search")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAvailabilityController.java:L139 — @GetMapping("/slots")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAvailabilityController.java:L149 — @GetMapping("/slots/{userId}")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAvailabilityController.java:L160 — @PostMapping("/slots")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAvailabilityController.java:L170 — @PostMapping("/slots/{userId}")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAvailabilityController.java:L181 — @DeleteMapping("/slots/{slotId}")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAvailabilityController.java:L190 — @PostMapping("/reserve")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAvailabilityController.java:L200 — @PostMapping("/release/{interviewId}")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarConnectionController.java:L22 — @RequestMapping({"/api/v1/calendar", "/api/calendar"})
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarConnectionController.java:L30 — @GetMapping("/connections")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarConnectionController.java:L38 — @DeleteMapping("/connections/{id}")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarConnectionController.java:L47 — @GetMapping("/connections/{id}/calendars")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarConnectionController.java:L56 — @PostMapping("/connections/{id}/select-calendar")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarConnectionController.java:L66 — @PutMapping("/connections/{id}/settings")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarConnectionController.java:L76 — @PostMapping("/connections/{id}/sync")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarConnectionController.java:L85 — @GetMapping("/connections/{id}/history")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarConnectionController.java:L94 — @GetMapping("/sync/history")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarConnectionController.java:L102 — @PostMapping("/sync/retry-failed")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarConnectionController.java:L110 — @GetMapping("/conflicts")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarConnectionController.java:L122 — @GetMapping("/conflicts/summary")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarConnectionController.java:L130 — @GetMapping("/conflicts/{id}")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarConnectionController.java:L139 — @PostMapping("/conflicts/{id}/resolve")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarConnectionController.java:L149 — @PostMapping("/events/{id}/sync")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarConnectionController.java:L158 — @GetMapping("/events/{id}/sync-status")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarConnectionController.java:L167 — @GetMapping("/events/{id}/ics")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarConnectionController.java:L179 — @GetMapping("/{provider}/connect")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarConnectionController.java:L188 — @GetMapping("/{provider}/callback")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarCoreController.java:L28 — @RequestMapping("/api/v1/calendars")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarCoreController.java:L35 — @GetMapping("/overview")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarCoreController.java:L43 — @GetMapping
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarCoreController.java:L54 — @GetMapping("/primary")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarCoreController.java:L62 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarCoreController.java:L71 — @PostMapping
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarCoreController.java:L81 — @PatchMapping("/{id}")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarCoreController.java:L91 — @PutMapping("/{id}")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarCoreController.java:L101 — @DeleteMapping("/{id}")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarCoreController.java:L110 — @GetMapping("/{id}/events")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarCoreController.java:L126 — @GetMapping("/events")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarCoreController.java:L163 — @PostMapping("/{id}/events")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarCoreController.java:L174 — @GetMapping("/events/{eventId}")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarCoreController.java:L183 — @PatchMapping("/events/{eventId}")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarCoreController.java:L193 — @PutMapping("/events/{eventId}")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarCoreController.java:L203 — @DeleteMapping("/events/{eventId}")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarCoreController.java:L213 — @PostMapping("/events/{eventId}/cancel")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarCoreController.java:L225 — @PostMapping("/events/{eventId}/rsvp")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarCoreController.java:L235 — @GetMapping("/{id}/permissions")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarCoreController.java:L244 — @PostMapping("/{id}/permissions")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarCoreController.java:L255 — @DeleteMapping("/{id}/permissions/{permissionId}")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarEventController.java:L17 — @RequestMapping("/api/v1/calendar-events")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarEventController.java:L23 — @GetMapping("/{eventId}")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarEventController.java:L32 — @PatchMapping("/{eventId}")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarEventController.java:L42 — @PutMapping("/{eventId}")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarEventController.java:L52 — @DeleteMapping("/{eventId}")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarEventController.java:L62 — @PostMapping("/{eventId}/cancel")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarEventController.java:L73 — @PostMapping("/{eventId}/reschedule")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarEventController.java:L83 — @GetMapping("/{eventId}/reschedule-history")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarEventController.java:L92 — @GetMapping("/{eventId}/attendance")
- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarEventController.java:L101 — @PostMapping("/{eventId}/attendance/{participantId}")

Frontend candidates:

- frontend\app\admin\calendar\index.html
- frontend\app\company-admin\calendar\index.html
- frontend\app\company-owner\calendar\index.html
- frontend\app\hiring-manager\calendar\index.html
- frontend\app\interviewer\calendar\calendar.api.js
- frontend\app\interviewer\calendar\calendar.css
- frontend\app\interviewer\calendar\calendar.html
- frontend\app\interviewer\calendar\calendar.js
- frontend\app\recruiter\calendar\calendar.api.js
- frontend\app\recruiter\calendar\calendar.css
- frontend\app\recruiter\calendar\calendar.html
- frontend\app\recruiter\calendar\calendar.js
- frontend\app\recruiter\calendar-sync.api.js
- frontend\app\superadmin\calendar\index.html
- frontend\app\user\calendar\calendar.css
- frontend\app\user\calendar\calendar.html
- frontend\app\user\calendar\calendar.js
- frontend\css\calendar\shared-calendar.css
- frontend\js\calendar\calendar-client.js
- frontend\js\calendar\calendar-view.js

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as calendar controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
