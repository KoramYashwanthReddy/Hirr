# user frontend/backend evidence

Mapping declarations:

- src/main/java/com/hyrrapp/modules/user/controller/AdminAuditLogController.java:L14 — @RequestMapping({"/api/admin/audit-logs", "/api/app/admin/audit-logs"})
- src/main/java/com/hyrrapp/modules/user/controller/AdminAuditLogController.java:L20 — @GetMapping
- src/main/java/com/hyrrapp/modules/user/controller/AdminAuditLogController.java:L32 — @GetMapping("/stats")
- src/main/java/com/hyrrapp/modules/user/controller/AdminDashboardController.java:L18 — @RequestMapping({"/api/admin/dashboard", "/api/app/admin/dashboard", "/api/admin/analytics", "/api/app/admin/analytics"})
- src/main/java/com/hyrrapp/modules/user/controller/AdminDashboardController.java:L24 — @GetMapping({"/stats", "/overview"})
- src/main/java/com/hyrrapp/modules/user/controller/AdminDashboardController.java:L31 — @GetMapping({"/user-growth", "/analytics/user-growth"})
- src/main/java/com/hyrrapp/modules/user/controller/AdminDashboardController.java:L38 — @GetMapping({"/role-distribution", "/analytics/role-distribution"})
- src/main/java/com/hyrrapp/modules/user/controller/AdminProfileGovernanceController.java:L20 — @RequestMapping({"/api/admin/governance", "/api/super-admin/governance"})
- src/main/java/com/hyrrapp/modules/user/controller/AdminProfileGovernanceController.java:L27 — @GetMapping("/overview")
- src/main/java/com/hyrrapp/modules/user/controller/AdminProfileGovernanceController.java:L33 — @GetMapping("/deletions")
- src/main/java/com/hyrrapp/modules/user/controller/AdminProfileGovernanceController.java:L43 — @PostMapping("/deletions/{id}/review")
- src/main/java/com/hyrrapp/modules/user/controller/AdminProfileGovernanceController.java:L54 — @GetMapping("/corrections")
- src/main/java/com/hyrrapp/modules/user/controller/AdminProfileGovernanceController.java:L64 — @PostMapping("/corrections/{id}/review")
- src/main/java/com/hyrrapp/modules/user/controller/AdminProfileGovernanceController.java:L74 — @GetMapping("/profile-completion")
- src/main/java/com/hyrrapp/modules/user/controller/AdminUserController.java:L26 — @RequestMapping({"/api/admin/users", "/api/app/admin/users"})
- src/main/java/com/hyrrapp/modules/user/controller/AdminUserController.java:L37 — @GetMapping
- src/main/java/com/hyrrapp/modules/user/controller/AdminUserController.java:L46 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/user/controller/AdminUserController.java:L52 — @GetMapping("/{id}/detail")
- src/main/java/com/hyrrapp/modules/user/controller/AdminUserController.java:L58 — @PostMapping
- src/main/java/com/hyrrapp/modules/user/controller/AdminUserController.java:L68 — @PutMapping("/{id}")
- src/main/java/com/hyrrapp/modules/user/controller/AdminUserController.java:L83 — @PatchMapping("/{id}/role")
- src/main/java/com/hyrrapp/modules/user/controller/AdminUserController.java:L106 — @PostMapping("/{id}/reset-password")
- src/main/java/com/hyrrapp/modules/user/controller/AdminUserController.java:L131 — @PostMapping("/{id}/send-email")
- src/main/java/com/hyrrapp/modules/user/controller/AdminUserController.java:L178 — @PostMapping("/{id}/impersonate")
- src/main/java/com/hyrrapp/modules/user/controller/AdminUserController.java:L202 — @PutMapping("/{id}/status")
- src/main/java/com/hyrrapp/modules/user/controller/AdminUserController.java:L217 — @DeleteMapping("/{id}")
- src/main/java/com/hyrrapp/modules/user/controller/AdminUserController.java:L231 — @PostMapping("/{id}/restore")
- src/main/java/com/hyrrapp/modules/user/controller/AdminUserController.java:L240 — @DeleteMapping("/{id}/purge")
- src/main/java/com/hyrrapp/modules/user/controller/AdminUserController.java:L250 — @GetMapping("/export")
- src/main/java/com/hyrrapp/modules/user/controller/JobAlertController.java:L18 — @RequestMapping("/api/users/me/job-alerts")
- src/main/java/com/hyrrapp/modules/user/controller/JobAlertController.java:L24 — @GetMapping
- src/main/java/com/hyrrapp/modules/user/controller/JobAlertController.java:L32 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/user/controller/JobAlertController.java:L41 — @PostMapping
- src/main/java/com/hyrrapp/modules/user/controller/JobAlertController.java:L50 — @PutMapping("/{id}")
- src/main/java/com/hyrrapp/modules/user/controller/JobAlertController.java:L60 — @DeleteMapping("/{id}")
- src/main/java/com/hyrrapp/modules/user/controller/JobAlertController.java:L69 — @PostMapping("/{id}/evaluate")
- src/main/java/com/hyrrapp/modules/user/controller/JobPreferenceController.java:L22 — @RequestMapping("/api/users/me/job-preferences")
- src/main/java/com/hyrrapp/modules/user/controller/JobPreferenceController.java:L45 — @GetMapping
- src/main/java/com/hyrrapp/modules/user/controller/JobPreferenceController.java:L83 — @PutMapping
- src/main/java/com/hyrrapp/modules/user/controller/JobPreferenceController.java:L124 — @DeleteMapping
- src/main/java/com/hyrrapp/modules/user/controller/OnboardingController.java:L24 — @GetMapping("/api/users/me/onboarding")
- src/main/java/com/hyrrapp/modules/user/controller/OnboardingController.java:L31 — @PutMapping("/api/users/me/onboarding/about")
- src/main/java/com/hyrrapp/modules/user/controller/OnboardingController.java:L39 — @PutMapping("/api/users/me/onboarding/experience")
- src/main/java/com/hyrrapp/modules/user/controller/OnboardingController.java:L47 — @PutMapping("/api/users/me/onboarding/skills")
- src/main/java/com/hyrrapp/modules/user/controller/OnboardingController.java:L55 — @PutMapping("/api/users/me/onboarding/job-preferences")
- src/main/java/com/hyrrapp/modules/user/controller/OnboardingController.java:L63 — @PutMapping("/api/users/me/onboarding/career-goals")
- src/main/java/com/hyrrapp/modules/user/controller/OnboardingController.java:L71 — @PostMapping("/api/users/me/onboarding/complete")
- src/main/java/com/hyrrapp/modules/user/controller/OnboardingController.java:L78 — @GetMapping("/api/users/me/profile-completion")
- src/main/java/com/hyrrapp/modules/user/controller/OnboardingController.java:L85 — @GetMapping("/api/skills/search")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L23 — @GetMapping({"/api/v1/profile/analytics/health", "/api/profile/analytics/health"})
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L35 — @GetMapping({"/api/v1/profile/analytics/completeness", "/api/profile/analytics/completeness"})
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L47 — @GetMapping({"/api/v1/profile/analytics/optimization", "/api/profile/analytics/optimization"})
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L59 — @GetMapping({"/api/v1/profile/analytics/resume-consistency", "/api/profile/analytics/resume-consistency"})
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L71 — @GetMapping({"/api/v1/profile/analytics/views", "/api/profile/analytics/views"})
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L83 — @GetMapping({"/api/v1/profile/analytics/history", "/api/profile/analytics/history"})
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L96 — @PostMapping({"/api/v1/profile/analytics/recommendations/{code}/status", "/api/profile/analytics/recommendations/{code}/status"})
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L111 — @GetMapping({"/api/v1/recruiter/analytics/discovery", "/api/recruiter/analytics/discovery"})
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L129 — @GetMapping({"/api/v1/company/{companyId}/analytics/profile-health", "/api/company/{companyId}/analytics/profile-health"})
- src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java:L141 — @GetMapping({"/api/v1/admin/analytics/profile-health", "/api/admin/analytics/profile-health"})
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L17 — @RequestMapping({"/api/profile", "/api/users/me/profile", "/api/v1/profile"})
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L26 — @GetMapping("/completion")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L40 — @GetMapping
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L47 — @GetMapping({"/view/{userId}", "/{userId}", "/user/{userId}"})
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L55 — @PutMapping("/header-intro")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L63 — @PutMapping("/about")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L71 — @PutMapping("/contact-info")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L79 — @GetMapping("/preferences")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L86 — @PutMapping("/preferences")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L94 — @GetMapping({"/preferences/career", "/career-preferences"})
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L101 — @PutMapping({"/preferences/career", "/career-preferences"})
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L109 — @GetMapping({"/preferences/jobs", "/preferences/job-characteristics"})
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L116 — @PutMapping({"/preferences/jobs", "/preferences/job-characteristics"})
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L124 — @GetMapping("/preferences/compensation")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L131 — @PutMapping("/preferences/compensation")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L139 — @GetMapping("/preferences/availability")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L146 — @PutMapping("/preferences/availability")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L154 — @GetMapping("/preferences/contact")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L161 — @PutMapping("/preferences/contact")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L169 — @GetMapping("/preferences/goals")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L176 — @PutMapping("/preferences/goals")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L184 — @PutMapping("/custom-url")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L192 — @PutMapping("/causes")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L200 — @RequestMapping(value = {"/photo", "/photo/upload"}, method = {RequestMethod.PUT, RequestMethod.POST})
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L208 — @DeleteMapping("/photo")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L215 — @RequestMapping(value = {"/cover-photo", "/cover-photo/upload"}, method = {RequestMethod.PUT, RequestMethod.POST})
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L223 — @DeleteMapping("/cover-photo")
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L231 — @GetMapping({"/experiences", "/experience"})
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L238 — @GetMapping({"/experiences/{id}", "/experience/{id}"})
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L246 — @PostMapping({"/experiences", "/experience"})
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L254 — @PutMapping({"/experiences/{id}", "/experience/{id}"})
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L264 — @DeleteMapping({"/experiences/{id}", "/experience/{id}"})
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L273 — @GetMapping({"/educations", "/education"})
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L280 — @GetMapping({"/educations/{id}", "/education/{id}"})
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L288 — @PostMapping({"/educations", "/education"})
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L296 — @PutMapping({"/educations/{id}", "/education/{id}"})
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L306 — @DeleteMapping({"/educations/{id}", "/education/{id}"})
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L315 — @GetMapping({"/certifications", "/certification"})
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L322 — @GetMapping({"/certifications/{id}", "/certification/{id}"})
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L330 — @PostMapping({"/certifications", "/certification"})
- src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java:L338 — @PutMapping({"/certifications/{id}", "/certification/{id}"})

Frontend candidates:

- frontend\app\admin\users\api.js
- frontend\app\admin\users\index.html
- frontend\app\admin\users\script.js
- frontend\app\admin\users\style.css
- frontend\app\superadmin\users\api.js
- frontend\app\superadmin\users\index.html
- frontend\app\superadmin\users\script.js
- frontend\app\superadmin\users\style.css
- frontend\app\user\analytics\analytics.api.js
- frontend\app\user\analytics\analytics.css
- frontend\app\user\analytics\analytics.html
- frontend\app\user\analytics\analytics.js
- frontend\app\user\analytics\index.html
- frontend\app\user\api.js
- frontend\app\user\applications\application-detail.html
- frontend\app\user\applications\application-detail.js
- frontend\app\user\applications\applications.api.js
- frontend\app\user\applications\applications.css
- frontend\app\user\applications\applications.html
- frontend\app\user\applications\applications.js

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as user controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
