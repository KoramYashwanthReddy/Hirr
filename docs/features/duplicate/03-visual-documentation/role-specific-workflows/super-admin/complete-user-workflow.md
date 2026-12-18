# SUPER_ADMIN workflow in duplicate

Mapping candidates:

- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L40 — @PostMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L58 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L82 — @PostMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L98 — @PostMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L120 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L136 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L159 — @PostMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L171 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})

Full workflow and failure/recovery paths are unverified.

```mermaid
flowchart TD
 A[Role caller] --> B[Security checks]
 B --> C[Controller mapping]
 C --> D[Operation detail requires method audit]
```
