# SUPER_ADMIN workflow in screening

Mapping candidates:

- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L38 — @PostMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L51 — @PostMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L64 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L82 — @PostMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L98 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L117 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L128 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L143 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L157 — @PostMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L168 — @PutMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L180 — @DeleteMapping({"[api-route-redacted]", "[api-route-redacted]"})

Full workflow and failure/recovery paths are unverified.

```mermaid
flowchart TD
 A[Role caller] --> B[Security checks]
 B --> C[Controller mapping]
 C --> D[Operation detail requires method audit]
```
