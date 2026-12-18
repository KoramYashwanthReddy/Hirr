# analytics mapping source index

Mapping source lines 29, not unique endpoint count.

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

DTO candidates:

- src/main/java/com/hyrrapp/modules/analytics/dto/AnalyticsExportRequest.java
- src/main/java/com/hyrrapp/modules/analytics/dto/AnalyticsFilterRequest.java
- src/main/java/com/hyrrapp/modules/analytics/dto/AnalyticsOverviewResponse.java
- src/main/java/com/hyrrapp/modules/analytics/dto/ApplicationFunnelResponse.java
- src/main/java/com/hyrrapp/modules/analytics/dto/CandidateActivitySummaryDto.java
- src/main/java/com/hyrrapp/modules/analytics/dto/CompanyAnalyticsResponse.java
- src/main/java/com/hyrrapp/modules/analytics/dto/CompanyDashboardAnalyticsDto.java
- src/main/java/com/hyrrapp/modules/analytics/dto/CompanyUsageMetricsDto.java
- src/main/java/com/hyrrapp/modules/analytics/dto/ConversionRateResponse.java
- src/main/java/com/hyrrapp/modules/analytics/dto/EmploymentTypeAnalyticsResponse.java
- src/main/java/com/hyrrapp/modules/analytics/dto/FunnelStageResponse.java
- src/main/java/com/hyrrapp/modules/analytics/dto/InterviewAnalyticsSummaryResponse.java
- src/main/java/com/hyrrapp/modules/analytics/dto/JobPerformanceMetricsDto.java
- src/main/java/com/hyrrapp/modules/analytics/dto/JobTitleAnalyticsResponse.java
- src/main/java/com/hyrrapp/modules/analytics/dto/LocationAnalyticsResponse.java
- src/main/java/com/hyrrapp/modules/analytics/dto/MonthlyReportResponse.java
- src/main/java/com/hyrrapp/modules/analytics/dto/PerformanceReportResponse.java
- src/main/java/com/hyrrapp/modules/analytics/dto/PlatformOverviewAnalyticsDto.java
- src/main/java/com/hyrrapp/modules/analytics/dto/RecruiterWorkloadOverviewDto.java
- src/main/java/com/hyrrapp/modules/analytics/dto/RecruiterWorkloadSummaryDto.java
- src/main/java/com/hyrrapp/modules/analytics/dto/RecruitmentOverviewMetricsDto.java
- src/main/java/com/hyrrapp/modules/analytics/dto/StatusAnalyticsResponse.java
- src/main/java/com/hyrrapp/modules/analytics/dto/SuperAdminUsageAggregateItemDto.java
- src/main/java/com/hyrrapp/modules/analytics/dto/TimeToStageResponse.java
- src/main/java/com/hyrrapp/modules/analytics/dto/TrendPointResponse.java
