# recommendation frontend/backend evidence

Mapping declarations:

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
- src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateDiscoveryController.java:L225 — @GetMapping("/{candidateId}/similar")
- src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateDiscoveryController.java:L242 — @GetMapping("/compare")
- src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateJobMatchingController.java:L28 — @RequestMapping({"/api/v1/recommendations", "/api/recommendations"})
- src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateJobMatchingController.java:L112 — @GetMapping({"/match/jobs/{jobId}", "/jobs/{jobId}/match"})
- src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateJobMatchingController.java:L130 — @GetMapping({"/match/jobs/{jobId}/skills-gap", "/jobs/{jobId}/skills-gap"})
- src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateJobMatchingController.java:L148 — @GetMapping("/match/jobs")
- src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateJobMatchingController.java:L164 — @GetMapping("/match/jobs/{jobId}/candidates")
- src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateJobMatchingController.java:L181 — @GetMapping("/match/jobs/{jobId}/candidates/{candidateId}")
- src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateJobMatchingController.java:L195 — @GetMapping({"/match/jobs/{jobId}/explanation", "/jobs/{jobId}/match/explanation"})
- src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateJobMatchingController.java:L215 — @GetMapping("/match/jobs/{jobId}/candidates/{candidateId}/explanation")
- src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateJobMatchingController.java:L232 — @PostMapping({"/match/jobs/{jobId}/recompute", "/jobs/{jobId}/match/recompute"})
- src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateJobMatchingController.java:L250 — @GetMapping({"/match/jobs/{jobId}/inputs", "/jobs/{jobId}/match/inputs"})
- src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateJobMatchingController.java:L267 — @GetMapping({"/match/jobs/{jobId}/canonical", "/jobs/{jobId}/match/canonical"})
- src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateNextActionController.java:L29 — @RequestMapping("/api/v1/recommendations/candidate")
- src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateNextActionController.java:L42 — @GetMapping("/next-actions")
- src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateNextActionController.java:L55 — @GetMapping("/insights")
- src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateNextActionController.java:L68 — @GetMapping("/applications/next-steps")
- src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateNextActionController.java:L81 — @PostMapping("/match/evaluate")
- src/main/java/com/hyrrapp/modules/recommendation/controller/CareerIntelligenceController.java:L28 — @RequestMapping("/api/v1/recommendations/career-intelligence")
- src/main/java/com/hyrrapp/modules/recommendation/controller/CareerIntelligenceController.java:L39 — @GetMapping("/me")
- src/main/java/com/hyrrapp/modules/recommendation/controller/CareerIntelligenceController.java:L52 — @GetMapping("/skills")
- src/main/java/com/hyrrapp/modules/recommendation/controller/CareerIntelligenceController.java:L65 — @PostMapping("/skills")
- src/main/java/com/hyrrapp/modules/recommendation/controller/CareerIntelligenceController.java:L80 — @PutMapping("/skills/{id}")
- src/main/java/com/hyrrapp/modules/recommendation/controller/CareerIntelligenceController.java:L95 — @DeleteMapping("/skills/{id}")
- src/main/java/com/hyrrapp/modules/recommendation/controller/CareerIntelligenceController.java:L109 — @GetMapping("/jobs/{jobId}/match")
- src/main/java/com/hyrrapp/modules/recommendation/controller/HiringActionRecommendationController.java:L34 — @RequestMapping("/api/v1/recommendations/hiring-actions")
- src/main/java/com/hyrrapp/modules/recommendation/controller/HiringActionRecommendationController.java:L44 — @GetMapping
- src/main/java/com/hyrrapp/modules/recommendation/controller/HiringActionRecommendationController.java:L75 — @GetMapping("/overview")
- src/main/java/com/hyrrapp/modules/recommendation/controller/HiringActionRecommendationController.java:L87 — @GetMapping("/{actionId}")
- src/main/java/com/hyrrapp/modules/recommendation/controller/HiringActionRecommendationController.java:L100 — @PostMapping("/{actionId}/dismiss")
- src/main/java/com/hyrrapp/modules/recommendation/controller/HiringActionRecommendationController.java:L114 — @PostMapping("/{actionId}/start")
- src/main/java/com/hyrrapp/modules/recommendation/controller/HiringActionRecommendationController.java:L127 — @GetMapping("/tasks")
- src/main/java/com/hyrrapp/modules/recommendation/controller/HiringActionRecommendationController.java:L139 — @PostMapping("/tasks")
- src/main/java/com/hyrrapp/modules/recommendation/controller/HiringActionRecommendationController.java:L152 — @PatchMapping("/tasks/{taskId}/complete")
- src/main/java/com/hyrrapp/modules/recommendation/controller/HiringActionRecommendationController.java:L165 — @DeleteMapping("/tasks/{taskId}")
- src/main/java/com/hyrrapp/modules/recommendation/controller/InterviewPrepRecommendationController.java:L24 — @RequestMapping("/api/v1/recommendations/interview-prep")
- src/main/java/com/hyrrapp/modules/recommendation/controller/InterviewPrepRecommendationController.java:L32 — @GetMapping
- src/main/java/com/hyrrapp/modules/recommendation/controller/InterviewPrepRecommendationController.java:L54 — @GetMapping("/interviews/{interviewId}")
- src/main/java/com/hyrrapp/modules/recommendation/controller/InterviewPrepRecommendationController.java:L64 — @GetMapping("/overview")
- src/main/java/com/hyrrapp/modules/recommendation/controller/InterviewPrepRecommendationController.java:L73 — @PatchMapping("/interviews/{interviewId}/checklist")
- src/main/java/com/hyrrapp/modules/recommendation/controller/InterviewPrepRecommendationController.java:L84 — @PostMapping("/{recommendationId}/dismiss")
- src/main/java/com/hyrrapp/modules/recommendation/controller/InterviewPrepRecommendationController.java:L94 — @GetMapping("/hiring-manager")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationConfigController.java:L23 — @RequestMapping("/api/v1/recommendations/config")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationConfigController.java:L34 — @GetMapping
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationConfigController.java:L47 — @PutMapping("/global")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationConfigController.java:L60 — @GetMapping("/tenant/{companyId}")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationConfigController.java:L74 — @PutMapping("/tenant/{companyId}")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationConfigController.java:L88 — @GetMapping("/feature-flags")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationDiversityController.java:L27 — @RequestMapping("/api/v1/recommendations/diversity")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationDiversityController.java:L38 — @PostMapping("/filter")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationDiversityController.java:L65 — @GetMapping("/config")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationDiversityController.java:L80 — @PutMapping("/config")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationDiversityController.java:L94 — @PostMapping("/cache/clear")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationFeedbackController.java:L29 — @RequestMapping("/api/v1/recommendations/feedback")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationFeedbackController.java:L36 — @PostMapping
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationFeedbackController.java:L46 — @PostMapping("/dismiss")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationFeedbackController.java:L56 — @PostMapping("/restore")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationFeedbackController.java:L67 — @GetMapping("/status/{category}/{targetId}")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationFeedbackController.java:L78 — @GetMapping("/suppressed")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationFeedbackController.java:L88 — @GetMapping
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationFeedbackController.java:L100 — @DeleteMapping("/{category}/{targetId}")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationFeedController.java:L52 — @RequestMapping("/api/v1/recommendations")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationFeedController.java:L68 — @GetMapping("/jobs")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationFeedController.java:L123 — @GetMapping("/jobs/{jobId:[0-9]+}")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationFeedController.java:L149 — @PostMapping("/jobs/{jobId:[0-9]+}/feedback")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationFeedController.java:L181 — @PostMapping("/jobs/{jobId}/save")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationFeedController.java:L198 — @DeleteMapping("/jobs/{jobId}/save")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationFeedController.java:L214 — @GetMapping("/jobs/saved")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationFeedController.java:L259 — @GetMapping("/jobs/{jobId}/similar")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationFeedController.java:L274 — @GetMapping("/jobs/{jobId}/alternatives")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationFeedController.java:L291 — @GetMapping("/jobs/alternatives")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationFeedController.java:L305 — @GetMapping("/people")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationFeedController.java:L353 — @GetMapping("/companies")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationFeedController.java:L399 — @GetMapping("/skills")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationHistoryController.java:L25 — @RequestMapping("/api/v1/recommendations/history")

Frontend candidates:

- frontend\app\admin\recommendations\index.html
- frontend\app\admin\recommendations\recommendation-config.css
- frontend\app\admin\recommendations\recommendation-config.js
- frontend\app\superadmin\recommendation-governance\index.html
- frontend\app\superadmin\recommendation-governance\recommendation-governance.api.js
- frontend\app\superadmin\recommendation-governance\recommendation-governance.css
- frontend\app\superadmin\recommendation-governance\recommendation-governance.js
- frontend\app\user\dashboard\candidate-recommendations.js
- frontend\app\user\profile\recommendation-modal\recommendation-modal.api.js
- frontend\app\user\profile\recommendation-modal\recommendation-modal.css
- frontend\app\user\profile\recommendation-modal\recommendation-modal.html
- frontend\app\user\profile\recommendation-modal\recommendation-modal.js
- frontend\app\user\settings\forms\recommendation-preferences\recommendation-preferences.css
- frontend\app\user\settings\forms\recommendation-preferences\recommendation-preferences.html
- frontend\app\user\settings\forms\recommendation-preferences\recommendation-preferences.js
- frontend\css\recommendations.css
- frontend\css\recommendations-analytics.css
- frontend\css\recommendations-experiments.css
- frontend\js\components\recommendations\recommendation-analytics.js
- frontend\js\components\recommendations\recommendation-api.js

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as recommendation controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
