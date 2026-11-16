# HIRING_MANAGER workflow in user

Mapping candidates:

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

Full workflow and failure/recovery paths are unverified.

```mermaid
flowchart TD
 A[Role caller] --> B[Security checks]
 B --> C[Controller mapping]
 C --> D[Operation detail requires method audit]
```
