# HIRING_MANAGER workflow in recommendation

Mapping candidates:

- src/main/java/com/hyrrapp/modules/recommendation/analytics/controller/RecommendationAnalyticsController.java:L28 — @RequestMapping("/api/v1/recommendations/analytics")
- src/main/java/com/hyrrapp/modules/recommendation/analytics/controller/RecommendationAnalyticsController.java:L38 — @GetMapping("/overview")
- src/main/java/com/hyrrapp/modules/recommendation/analytics/controller/RecommendationAnalyticsController.java:L63 — @GetMapping("/engagement")
- src/main/java/com/hyrrapp/modules/recommendation/analytics/controller/RecommendationAnalyticsController.java:L88 — @GetMapping("/outcomes")
- src/main/java/com/hyrrapp/modules/recommendation/analytics/controller/RecommendationAnalyticsController.java:L111 — @GetMapping("/quality")
- src/main/java/com/hyrrapp/modules/recommendation/analytics/controller/RecommendationAnalyticsController.java:L136 — @GetMapping("/performance")
- src/main/java/com/hyrrapp/modules/recommendation/analytics/controller/RecommendationAnalyticsController.java:L153 — @GetMapping("/comparison")
- src/main/java/com/hyrrapp/modules/recommendation/analytics/controller/RecommendationAnalyticsController.java:L173 — @GetMapping("/catalog")
- src/main/java/com/hyrrapp/modules/recommendation/analytics/controller/RecommendationAnalyticsController.java:L183 — @GetMapping("/company/{companyId}")
- src/main/java/com/hyrrapp/modules/recommendation/analytics/controller/RecommendationAnalyticsController.java:L202 — @PostMapping("/snapshot")
- src/main/java/com/hyrrapp/modules/recommendation/analytics/controller/RecommendationAnalyticsController.java:L224 — @PostMapping("/cache/clear")
- src/main/java/com/hyrrapp/modules/recommendation/cache/controller/RecommendationCacheOperationsController.java:L25 — @RequestMapping("/api/v1/recommendations/cache")
- src/main/java/com/hyrrapp/modules/recommendation/cache/controller/RecommendationCacheOperationsController.java:L33 — @GetMapping("/metrics")
- src/main/java/com/hyrrapp/modules/recommendation/cache/controller/RecommendationCacheOperationsController.java:L40 — @PostMapping("/metrics/reset")
- src/main/java/com/hyrrapp/modules/recommendation/cache/controller/RecommendationCacheOperationsController.java:L47 — @PostMapping("/clear")
- src/main/java/com/hyrrapp/modules/recommendation/cache/controller/RecommendationCacheOperationsController.java:L79 — @GetMapping("/validate-key")
- src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateDiscoveryController.java:L34 — @RequestMapping("/api/v1/recommendations/candidates")
- src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateDiscoveryController.java:L46 — @GetMapping
- src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateDiscoveryController.java:L130 — @GetMapping("/context")
- src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateDiscoveryController.java:L142 — @GetMapping("/{candidateId}")
- src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateDiscoveryController.java:L156 — @PostMapping("/{candidateId}/dismiss")
- src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateDiscoveryController.java:L170 — @DeleteMapping("/{candidateId}/dismiss")
- src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateDiscoveryController.java:L183 — @PostMapping("/{candidateId}/save")
- src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateDiscoveryController.java:L197 — @DeleteMapping("/{candidateId}/save")
- src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateDiscoveryController.java:L210 — @GetMapping("/saved")

Full workflow and failure/recovery paths are unverified.

```mermaid
flowchart TD
 A[Role caller] --> B[Security checks]
 B --> C[Controller mapping]
 C --> D[Operation detail requires method audit]
```
