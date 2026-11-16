# cache frontend/backend evidence

Mapping declarations:

- src/main/java/com/hyrrapp/modules/cache/distributed/controller/SuperAdminDistributedCacheController.java:L22 — @RequestMapping({"/api/v1/admin/cache/distributed", "/api/super-admin/cache/distributed"})
- src/main/java/com/hyrrapp/modules/cache/distributed/controller/SuperAdminDistributedCacheController.java:L32 — @GetMapping("/metrics")
- src/main/java/com/hyrrapp/modules/cache/distributed/controller/SuperAdminDistributedCacheController.java:L37 — @GetMapping("/policies")
- src/main/java/com/hyrrapp/modules/cache/distributed/controller/SuperAdminDistributedCacheController.java:L42 — @PostMapping("/evict")
- src/main/java/com/hyrrapp/modules/cache/distributed/controller/SuperAdminDistributedCacheController.java:L63 — @GetMapping("/invalidations/failures")
- src/main/java/com/hyrrapp/modules/cache/distributed/controller/SuperAdminDistributedCacheController.java:L68 — @GetMapping("/invalidations/recent")
- src/main/java/com/hyrrapp/modules/cache/distributed/controller/SuperAdminDistributedCacheController.java:L73 — @PostMapping("/invalidations/{id}/retry")
- src/main/java/com/hyrrapp/modules/cache/distributed/controller/SuperAdminDistributedCacheController.java:L78 — @PostMapping("/invalidations/retry-all")
- src/main/java/com/hyrrapp/modules/cache/distributed/controller/SuperAdminDistributedCacheController.java:L87 — @PostMapping("/policies/{namespace}/status")
- src/main/java/com/hyrrapp/modules/cache/distributed/controller/SuperAdminDistributedCacheController.java:L95 — @GetMapping("/outage-policies")

Frontend candidates:

- frontend\app\superadmin\cache\cache.js
- frontend\app\superadmin\cache\index.html

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as cache controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
