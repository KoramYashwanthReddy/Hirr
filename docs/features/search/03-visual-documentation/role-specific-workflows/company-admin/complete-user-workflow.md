# COMPANY_ADMIN workflow in search

Mapping candidates:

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

Full workflow and failure/recovery paths are unverified.

```mermaid
flowchart TD
 A[Role caller] --> B[Security checks]
 B --> C[Controller mapping]
 C --> D[Operation detail requires method audit]
```
