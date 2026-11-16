# SUPER_ADMIN — search

Status IMPLEMENTED_UNVERIFIED. Present in global Role enum.

Evidence:

- src/main/java/com/hyrrapp/modules/search/abuse/controller/SearchAbuseProtectionController.java:L30 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/search/abuse/controller/SearchAbuseProtectionController.java:L40 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/search/abuse/controller/SearchAbuseProtectionController.java:L52 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/search/abuse/controller/SearchAbuseProtectionController.java:L61 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/search/abuse/controller/SearchAbuseProtectionController.java:L72 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/search/abuse/controller/SearchAbuseProtectionController.java:L83 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/search/abuse/controller/SearchAbuseProtectionController.java:L96 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/search/abuse/controller/SearchAbuseProtectionController.java:L105 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/search/controller/GlobalSearchController.java:L13 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/search/freshness/controller/SearchIndexFreshnessController.java:L30 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/search/freshness/controller/SearchIndexFreshnessController.java:L40 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/search/freshness/controller/SearchIndexFreshnessController.java:L54 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/search/freshness/controller/SearchIndexFreshnessController.java:L67 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/search/freshness/controller/SearchIndexFreshnessController.java:L78 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/search/freshness/controller/SearchIndexFreshnessController.java:L88 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/search/freshness/controller/SearchIndexFreshnessController.java:L101 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/search/freshness/controller/SearchIndexFreshnessController.java:L114 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/search/performance/controller/SearchPerformanceProfilingController.java:L30 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/search/performance/controller/SearchPerformanceProfilingController.java:L40 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/search/performance/controller/SearchPerformanceProfilingController.java:L49 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/search/performance/controller/SearchPerformanceProfilingController.java:L59 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/search/performance/controller/SearchPerformanceProfilingController.java:L70 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/search/performance/controller/SearchPerformanceProfilingController.java:L79 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/search/performance/controller/SearchPerformanceProfilingController.java:L89 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/search/performance/controller/SearchPerformanceProfilingController.java:L98 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
