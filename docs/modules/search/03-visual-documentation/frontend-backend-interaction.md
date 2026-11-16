# search frontend/backend evidence

Mapping declarations:

- src/main/java/com/hyrrapp/modules/search/abuse/controller/SearchAbuseProtectionController.java:L23 — @RequestMapping({"/api/v1/search/abuse", "/api/v1/search/admin/abuse", "/api/v1/search/governance/abuse"})
- src/main/java/com/hyrrapp/modules/search/abuse/controller/SearchAbuseProtectionController.java:L29 — @GetMapping("/overview")
- src/main/java/com/hyrrapp/modules/search/abuse/controller/SearchAbuseProtectionController.java:L39 — @GetMapping("/incidents")
- src/main/java/com/hyrrapp/modules/search/abuse/controller/SearchAbuseProtectionController.java:L51 — @GetMapping("/restrictions")
- src/main/java/com/hyrrapp/modules/search/abuse/controller/SearchAbuseProtectionController.java:L60 — @PostMapping("/restrictions")
- src/main/java/com/hyrrapp/modules/search/abuse/controller/SearchAbuseProtectionController.java:L71 — @DeleteMapping("/restrictions/{id}")
- src/main/java/com/hyrrapp/modules/search/abuse/controller/SearchAbuseProtectionController.java:L82 — @PostMapping("/validate-query")
- src/main/java/com/hyrrapp/modules/search/abuse/controller/SearchAbuseProtectionController.java:L95 — @GetMapping("/config")
- src/main/java/com/hyrrapp/modules/search/abuse/controller/SearchAbuseProtectionController.java:L104 — @PutMapping("/config")
- src/main/java/com/hyrrapp/modules/search/controller/ApplicationSearchController.java:L18 — @RequestMapping("/api/applications/search")
- src/main/java/com/hyrrapp/modules/search/controller/ApplicationSearchController.java:L24 — @GetMapping
- src/main/java/com/hyrrapp/modules/search/controller/CandidateSearchController.java:L16 — @RequestMapping("/api/v1/search")
- src/main/java/com/hyrrapp/modules/search/controller/CandidateSearchController.java:L34 — @GetMapping
- src/main/java/com/hyrrapp/modules/search/controller/CandidateSearchController.java:L93 — @GetMapping("/suggestions")
- src/main/java/com/hyrrapp/modules/search/controller/CandidateSearchController.java:L103 — @GetMapping("/autocomplete")
- src/main/java/com/hyrrapp/modules/search/controller/CandidateSearchController.java:L121 — @GetMapping("/query-suggestions")
- src/main/java/com/hyrrapp/modules/search/controller/CandidateSearchController.java:L131 — @GetMapping("/popular")
- src/main/java/com/hyrrapp/modules/search/controller/CandidateSearchController.java:L143 — @GetMapping("/facets")
- src/main/java/com/hyrrapp/modules/search/controller/CandidateSearchController.java:L171 — @GetMapping("/recent")
- src/main/java/com/hyrrapp/modules/search/controller/CandidateSearchController.java:L183 — @PostMapping("/recent")
- src/main/java/com/hyrrapp/modules/search/controller/CandidateSearchController.java:L196 — @DeleteMapping("/recent/{id}")
- src/main/java/com/hyrrapp/modules/search/controller/CandidateSearchController.java:L208 — @DeleteMapping("/recent")
- src/main/java/com/hyrrapp/modules/search/controller/CandidateSearchController.java:L225 — @GetMapping("/saved-queries")
- src/main/java/com/hyrrapp/modules/search/controller/CandidateSearchController.java:L243 — @PostMapping("/saved-queries")
- src/main/java/com/hyrrapp/modules/search/controller/CandidateSearchController.java:L260 — @GetMapping("/saved-queries/{id}")
- src/main/java/com/hyrrapp/modules/search/controller/CandidateSearchController.java:L273 — @PutMapping("/saved-queries/{id}")
- src/main/java/com/hyrrapp/modules/search/controller/CandidateSearchController.java:L291 — @DeleteMapping("/saved-queries/{id}")
- src/main/java/com/hyrrapp/modules/search/controller/CandidateSearchController.java:L300 — @PostMapping("/saved-queries/{id}/duplicate")
- src/main/java/com/hyrrapp/modules/search/controller/CandidateSearchController.java:L324 — @PostMapping("/saved-queries/{id}/execute")
- src/main/java/com/hyrrapp/modules/search/controller/GlobalSearchController.java:L12 — @RequestMapping("/api/search")
- src/main/java/com/hyrrapp/modules/search/controller/GlobalSearchController.java:L19 — @GetMapping({"/global", "/admin", "/query"})
- src/main/java/com/hyrrapp/modules/search/controller/InterviewSearchController.java:L18 — @RequestMapping("/api/interviews/search")
- src/main/java/com/hyrrapp/modules/search/controller/InterviewSearchController.java:L24 — @GetMapping
- src/main/java/com/hyrrapp/modules/search/controller/JobSearchController.java:L23 — @RequestMapping("/api/v1/jobs")
- src/main/java/com/hyrrapp/modules/search/controller/JobSearchController.java:L102 — @GetMapping({"", "/search"})
- src/main/java/com/hyrrapp/modules/search/controller/JobSearchController.java:L198 — @GetMapping("/search/filters")
- src/main/java/com/hyrrapp/modules/search/controller/JobSearchController.java:L205 — @GetMapping("/search/suggestions")
- src/main/java/com/hyrrapp/modules/search/controller/JobSearchController.java:L215 — @GetMapping("/{id:[0-9]+}")
- src/main/java/com/hyrrapp/modules/search/controller/JobSearchController.java:L241 — @GetMapping("/{id:[0-9]+}/verification-evidence")
- src/main/java/com/hyrrapp/modules/search/controller/JobSearchController.java:L259 — @PostMapping("/{id:[0-9]+}/save")
- src/main/java/com/hyrrapp/modules/search/controller/JobSearchController.java:L271 — @DeleteMapping("/{id:[0-9]+}/save")
- src/main/java/com/hyrrapp/modules/search/controller/JobSearchController.java:L283 — @GetMapping("/saved")
- src/main/java/com/hyrrapp/modules/search/controller/JobSearchController.java:L296 — @PostMapping("/{id:[0-9]+}/dismiss")
- src/main/java/com/hyrrapp/modules/search/controller/JobSearchController.java:L317 — @PostMapping("/{id:[0-9]+}/undo-dismiss")
- src/main/java/com/hyrrapp/modules/search/controller/JobSearchController.java:L337 — @GetMapping("/recommendations")
- src/main/java/com/hyrrapp/modules/search/controller/JobSearchController.java:L355 — @GetMapping("/{jobId:[0-9]+}/match")
- src/main/java/com/hyrrapp/modules/search/controller/JobSearchController.java:L374 — @GetMapping("/{jobId:[0-9]+}/skills-gap")
- src/main/java/com/hyrrapp/modules/search/controller/JobSearchController.java:L393 — @GetMapping("/{jobId:[0-9]+}/recommended-candidates")
- src/main/java/com/hyrrapp/modules/search/controller/SavedSearchController.java:L20 — @RequestMapping("/api/v1/search/saved")
- src/main/java/com/hyrrapp/modules/search/controller/SavedSearchController.java:L26 — @GetMapping
- src/main/java/com/hyrrapp/modules/search/controller/SavedSearchController.java:L43 — @PostMapping
- src/main/java/com/hyrrapp/modules/search/controller/SavedSearchController.java:L53 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/search/controller/SavedSearchController.java:L62 — @PutMapping("/{id}")
- src/main/java/com/hyrrapp/modules/search/controller/SavedSearchController.java:L72 — @PostMapping("/{id}/duplicate")
- src/main/java/com/hyrrapp/modules/search/controller/SavedSearchController.java:L83 — @DeleteMapping("/{id}")
- src/main/java/com/hyrrapp/modules/search/controller/SavedSearchController.java:L92 — @PostMapping("/{id}/execute")
- src/main/java/com/hyrrapp/modules/search/controller/SavedSearchController.java:L107 — @PatchMapping("/{id}/alert")
- src/main/java/com/hyrrapp/modules/search/controller/SavedSearchController.java:L117 — @GetMapping("/{id}/history")
- src/main/java/com/hyrrapp/modules/search/controller/SavedSearchController.java:L132 — @PostMapping("/{id}/evaluate-now")
- src/main/java/com/hyrrapp/modules/search/controller/SearchDynamicFilterController.java:L20 — @RequestMapping("/api/v1/search/filters")
- src/main/java/com/hyrrapp/modules/search/controller/SearchDynamicFilterController.java:L26 — @GetMapping("/definitions")
- src/main/java/com/hyrrapp/modules/search/controller/SearchDynamicFilterController.java:L81 — @PostMapping("/validate")
- src/main/java/com/hyrrapp/modules/search/controller/SearchDynamicFilterController.java:L90 — @PostMapping("/preview")
- src/main/java/com/hyrrapp/modules/search/controller/SearchDynamicFilterController.java:L99 — @PostMapping("/execute")
- src/main/java/com/hyrrapp/modules/search/controller/SearchDynamicFilterController.java:L125 — @PostMapping("/facets")
- src/main/java/com/hyrrapp/modules/search/controller/SearchExportController.java:L25 — @RequestMapping("/api/v1/search/exports")
- src/main/java/com/hyrrapp/modules/search/controller/SearchExportController.java:L32 — @GetMapping("/fields")
- src/main/java/com/hyrrapp/modules/search/controller/SearchExportController.java:L41 — @PostMapping("/preview")
- src/main/java/com/hyrrapp/modules/search/controller/SearchExportController.java:L51 — @PostMapping
- src/main/java/com/hyrrapp/modules/search/controller/SearchExportController.java:L61 — @GetMapping("/{jobId}")
- src/main/java/com/hyrrapp/modules/search/controller/SearchExportController.java:L71 — @GetMapping
- src/main/java/com/hyrrapp/modules/search/controller/SearchExportController.java:L82 — @PostMapping("/{jobId}/cancel")
- src/main/java/com/hyrrapp/modules/search/controller/SearchHighlightController.java:L18 — @RequestMapping("/api/v1/search/highlighting")
- src/main/java/com/hyrrapp/modules/search/controller/SearchHighlightController.java:L24 — @PostMapping("/snippets")
- src/main/java/com/hyrrapp/modules/search/controller/SearchHighlightController.java:L37 — @PostMapping("/batch")
- src/main/java/com/hyrrapp/modules/search/controller/SearchHighlightController.java:L49 — @GetMapping("/config")
- src/main/java/com/hyrrapp/modules/search/controller/SearchHistoryController.java:L23 — @RequestMapping("/api/v1/search/history")
- src/main/java/com/hyrrapp/modules/search/controller/SearchHistoryController.java:L29 — @GetMapping
- src/main/java/com/hyrrapp/modules/search/controller/SearchHistoryController.java:L57 — @PostMapping
- src/main/java/com/hyrrapp/modules/search/controller/SearchHistoryController.java:L67 — @GetMapping("/{executionId}")
- src/main/java/com/hyrrapp/modules/search/controller/SearchHistoryController.java:L76 — @PostMapping("/{executionId}/re-execute")
- src/main/java/com/hyrrapp/modules/search/controller/SearchHistoryController.java:L91 — @DeleteMapping("/{executionId}")
- src/main/java/com/hyrrapp/modules/search/controller/SearchHistoryController.java:L100 — @DeleteMapping
- src/main/java/com/hyrrapp/modules/search/controller/SearchHistoryController.java:L108 — @PostMapping("/prune")
- src/main/java/com/hyrrapp/modules/search/controller/SearchIntelligenceController.java:L27 — @RequestMapping("/api/v1/search")
- src/main/java/com/hyrrapp/modules/search/controller/SearchIntelligenceController.java:L37 — @PostMapping("/skill-matching/evaluate")
- src/main/java/com/hyrrapp/modules/search/controller/SearchIntelligenceController.java:L62 — @PostMapping("/skill-matching/batch")
- src/main/java/com/hyrrapp/modules/search/controller/SearchIntelligenceController.java:L74 — @GetMapping("/skill-matching/synonyms")
- src/main/java/com/hyrrapp/modules/search/controller/SearchIntelligenceController.java:L90 — @PostMapping("/eligibility/evaluate")
- src/main/java/com/hyrrapp/modules/search/controller/SearchIntelligenceController.java:L151 — @PostMapping("/eligibility/batch")
- src/main/java/com/hyrrapp/modules/search/controller/SearchIntelligenceController.java:L163 — @PostMapping("/eligibility/combined")
- src/main/java/com/hyrrapp/modules/search/controller/SearchIntelligenceController.java:L171 — @GetMapping("/eligibility/levels")
- src/main/java/com/hyrrapp/modules/search/controller/SearchIntelligenceController.java:L181 — @PostMapping("/match-explanation/evaluate")
- src/main/java/com/hyrrapp/modules/search/controller/SearchIntelligenceController.java:L211 — @PostMapping("/match-explanation/batch")
- src/main/java/com/hyrrapp/modules/search/controller/SearchIntelligenceController.java:L222 — @PostMapping("/match-explanation/compare")
- src/main/java/com/hyrrapp/modules/search/controller/SearchIntelligenceController.java:L233 — @GetMapping("/match-explanation/config")
- src/main/java/com/hyrrapp/modules/search/controller/SearchIntelligenceController.java:L252 — @PostMapping("/cross-profile/compare-profiles")
- src/main/java/com/hyrrapp/modules/search/controller/SearchIntelligenceController.java:L286 — @PostMapping("/cross-profile/compare-against-job")
- src/main/java/com/hyrrapp/modules/search/controller/SearchIntelligenceController.java:L294 — @GetMapping("/cross-profile/competency-framework")
- src/main/java/com/hyrrapp/modules/search/controller/SearchIntelligenceController.java:L309 — @PostMapping("/comparison/evaluate")

Frontend candidates:

- frontend\app\admin\trusted-job-search-governance.js
- frontend\app\superadmin\search-governance\index.html
- frontend\app\superadmin\search-governance\search-governance.api.js
- frontend\app\superadmin\search-governance\search-governance.css
- frontend\app\superadmin\search-governance\search-governance.js
- frontend\app\support-knowledge-search\search.api.js
- frontend\app\support-knowledge-search\search.css
- frontend\app\support-knowledge-search\search.html
- frontend\app\support-knowledge-search\search.js
- frontend\app\user\search\search.api.js
- frontend\app\user\search\search.css
- frontend\app\user\search\search.html
- frontend\app\user\search\search.js
- frontend\app\user\search\search-state.js
- frontend\tests\candidate-search-workspace.test.mjs
- frontend\tests\job-discovery-search.test.mjs
- frontend\tests\module34-search-frontend-navigation.test.mjs
- frontend\tests\module35-search-state-management.test.mjs
- frontend\tests\module36-search-accessibility-responsive.test.mjs
- frontend\tests\module38-candidate-search-ux.test.mjs

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as search controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
