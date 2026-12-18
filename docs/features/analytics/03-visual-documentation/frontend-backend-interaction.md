# analytics frontend/backend evidence

Mapping declarations:

- src/main/java/com/hyrrapp/modules/analytics/controller/AnalyticsController.java:L15 — @RequestMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/analytics/controller/AnalyticsController.java:L22 — @GetMapping("/overview")
- src/main/java/com/hyrrapp/modules/analytics/controller/AnalyticsController.java:L30 — @GetMapping("/funnel")
- src/main/java/com/hyrrapp/modules/analytics/controller/AnalyticsController.java:L38 — @GetMapping("/conversions")
- src/main/java/com/hyrrapp/modules/analytics/controller/AnalyticsController.java:L46 — @GetMapping("/applications/trend")
- src/main/java/com/hyrrapp/modules/analytics/controller/AnalyticsController.java:L55 — @GetMapping("/applications/status")
- src/main/java/com/hyrrapp/modules/analytics/controller/AnalyticsController.java:L63 — @GetMapping("/applications/companies")
- src/main/java/com/hyrrapp/modules/analytics/controller/AnalyticsController.java:L72 — @GetMapping("/applications/job-titles")
- src/main/java/com/hyrrapp/modules/analytics/controller/AnalyticsController.java:L81 — @GetMapping("/applications/locations")
- src/main/java/com/hyrrapp/modules/analytics/controller/AnalyticsController.java:L90 — @GetMapping("/applications/employment-types")
- src/main/java/com/hyrrapp/modules/analytics/controller/AnalyticsController.java:L98 — @GetMapping("/interviews")
- src/main/java/com/hyrrapp/modules/analytics/controller/AnalyticsController.java:L106 — @GetMapping("/time-to-stage")
- src/main/java/com/hyrrapp/modules/analytics/controller/AnalyticsController.java:L114 — @GetMapping("/advanced-v2")
- src/main/java/com/hyrrapp/modules/analytics/controller/CanonicalAnalyticsController.java:L47 — @RequestMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/analytics/controller/CanonicalAnalyticsController.java:L181 — @GetMapping("/recruitment/overview")
- src/main/java/com/hyrrapp/modules/analytics/controller/CanonicalAnalyticsController.java:L211 — @GetMapping("/company/dashboard")
- src/main/java/com/hyrrapp/modules/analytics/controller/CanonicalAnalyticsController.java:L231 — @GetMapping("/recruitment/jobs/{jobId}")
- src/main/java/com/hyrrapp/modules/analytics/controller/CanonicalAnalyticsController.java:L245 — @GetMapping("/recruiters/workload")
- src/main/java/com/hyrrapp/modules/analytics/controller/CanonicalAnalyticsController.java:L271 — @GetMapping("/company/usage")
- src/main/java/com/hyrrapp/modules/analytics/controller/CanonicalAnalyticsController.java:L284 — @GetMapping("/candidate/summary")
- src/main/java/com/hyrrapp/modules/analytics/controller/CanonicalAnalyticsController.java:L296 — @GetMapping("/platform/overview")
- src/main/java/com/hyrrapp/modules/analytics/controller/CanonicalAnalyticsController.java:L310 — @GetMapping("/superadmin/dashboard")
- src/main/java/com/hyrrapp/modules/analytics/controller/CanonicalAnalyticsController.java:L324 — @GetMapping("/superadmin/usage/aggregate")
- src/main/java/com/hyrrapp/modules/analytics/controller/CanonicalAnalyticsController.java:L338 — @GetMapping("/company/reports/export")
- src/main/java/com/hyrrapp/modules/analytics/controller/CanonicalAnalyticsController.java:L392 — @PostMapping("/export/csv")
- src/main/java/com/hyrrapp/modules/analytics/controller/ReportController.java:L17 — @RequestMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/analytics/controller/ReportController.java:L23 — @GetMapping("/monthly")
- src/main/java/com/hyrrapp/modules/analytics/controller/ReportController.java:L33 — @GetMapping("/performance")
- src/main/java/com/hyrrapp/modules/analytics/controller/ReportController.java:L42 — @GetMapping("/export")

Frontend candidates:

- frontend\app\company-owner\analytics\analytics.api.js
- frontend\app\company-owner\analytics\analytics.css
- frontend\app\company-owner\analytics\analytics.html
- frontend\app\company-owner\analytics\analytics.js
- frontend\app\integrations\analytics\api.js
- frontend\app\integrations\analytics\index.html
- frontend\app\integrations\analytics\script.js
- frontend\app\integrations\analytics\style.css
- frontend\app\recruiter\analytics\analytics.api.js
- frontend\app\recruiter\analytics\analytics.css
- frontend\app\recruiter\analytics\analytics.html
- frontend\app\recruiter\analytics\analytics.js
- frontend\app\recruiter\referrals\budget-analytics.api.js
- frontend\app\recruiter\referrals\budget-analytics.css
- frontend\app\recruiter\referrals\budget-analytics.html
- frontend\app\recruiter\referrals\budget-analytics.js
- frontend\app\superadmin\analytics\api.js
- frontend\app\superadmin\analytics\index.html
- frontend\app\superadmin\analytics\script.js
- frontend\app\superadmin\analytics\style.css

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as analytics controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
