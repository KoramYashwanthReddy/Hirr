# dashboard frontend/backend evidence

Mapping declarations:

- src/main/java/com/hyrrapp/modules/dashboard/controller/DashboardController.java:L28 — @RequestMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/dashboard/controller/DashboardController.java:L34 — @GetMapping
- src/main/java/com/hyrrapp/modules/dashboard/controller/DashboardController.java:L41 — @GetMapping("/summary")
- src/main/java/com/hyrrapp/modules/dashboard/controller/DashboardController.java:L48 — @GetMapping("/applications")
- src/main/java/com/hyrrapp/modules/dashboard/controller/DashboardController.java:L55 — @GetMapping("/applications/status-distribution")
- src/main/java/com/hyrrapp/modules/dashboard/controller/DashboardController.java:L62 — @GetMapping("/applications/trend")
- src/main/java/com/hyrrapp/modules/dashboard/controller/DashboardController.java:L70 — @GetMapping("/interviews")
- src/main/java/com/hyrrapp/modules/dashboard/controller/DashboardController.java:L77 — @GetMapping("/interviews/status-distribution")
- src/main/java/com/hyrrapp/modules/dashboard/controller/DashboardController.java:L84 — @GetMapping("/interviews/upcoming")
- src/main/java/com/hyrrapp/modules/dashboard/controller/DashboardController.java:L92 — @GetMapping("/recent-activity")
- src/main/java/com/hyrrapp/modules/dashboard/controller/DashboardController.java:L100 — @GetMapping("/conversion")
- src/main/java/com/hyrrapp/modules/dashboard/controller/DashboardController.java:L107 — @GetMapping("/activity-summary")

Frontend candidates:

- frontend\app\admin\dashboard\api.js
- frontend\app\admin\dashboard\index.html
- frontend\app\admin\dashboard\script.js
- frontend\app\admin\dashboard\style.css
- frontend\app\billing-support-specialist\dashboard.api.js
- frontend\app\billing-support-specialist\dashboard.css
- frontend\app\billing-support-specialist\dashboard.html
- frontend\app\billing-support-specialist\dashboard.js
- frontend\app\company-admin\dashboard\dashboard.api.js
- frontend\app\company-admin\dashboard\dashboard.css
- frontend\app\company-admin\dashboard\dashboard.js
- frontend\app\company-admin\dashboard\index.html
- frontend\app\company-owner\dashboard\dashboard.api.js
- frontend\app\company-owner\dashboard\dashboard.css
- frontend\app\company-owner\dashboard\dashboard.html
- frontend\app\company-owner\dashboard\dashboard.js
- frontend\app\company-owner\dashboard\index.html
- frontend\app\customer-success-manager\dashboard.api.js
- frontend\app\customer-success-manager\dashboard.css
- frontend\app\customer-success-manager\dashboard.html

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as dashboard controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
