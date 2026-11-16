# SUPER_ADMIN workflow in cache

Mapping candidates:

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

Full workflow and failure/recovery paths are unverified.

```mermaid
flowchart TD
 A[Role caller] --> B[Security checks]
 B --> C[Controller mapping]
 C --> D[Operation detail requires method audit]
```
