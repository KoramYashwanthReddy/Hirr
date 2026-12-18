# dashboard mapping source index

Mapping source lines 12, not unique endpoint count.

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

DTO candidates:

- src/main/java/com/hyrrapp/modules/dashboard/dto/ActivitySummaryResponse.java
- src/main/java/com/hyrrapp/modules/dashboard/dto/ApplicationAnalyticsResponse.java
- src/main/java/com/hyrrapp/modules/dashboard/dto/ApplicationStatusCountResponse.java
- src/main/java/com/hyrrapp/modules/dashboard/dto/ApplicationTrendResponse.java
- src/main/java/com/hyrrapp/modules/dashboard/dto/ConversionAnalyticsResponse.java
- src/main/java/com/hyrrapp/modules/dashboard/dto/DashboardOverviewResponse.java
- src/main/java/com/hyrrapp/modules/dashboard/dto/DashboardSummaryResponse.java
- src/main/java/com/hyrrapp/modules/dashboard/dto/InterviewAnalyticsResponse.java
- src/main/java/com/hyrrapp/modules/dashboard/dto/InterviewStatusCountResponse.java
- src/main/java/com/hyrrapp/modules/dashboard/dto/RecentActivityResponse.java
- src/main/java/com/hyrrapp/modules/dashboard/dto/UpcomingInterviewResponse.java
