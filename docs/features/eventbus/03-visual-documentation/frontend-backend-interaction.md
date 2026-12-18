# eventbus frontend/backend evidence

Mapping declarations:

- src/main/java/com/hyrrapp/modules/eventbus/EventBusController.java:L21 — @RequestMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/eventbus/EventBusController.java:L27 — @GetMapping("/catalog")
- src/main/java/com/hyrrapp/modules/eventbus/EventBusController.java:L32 — @GetMapping("/history")
- src/main/java/com/hyrrapp/modules/eventbus/EventBusController.java:L43 — @GetMapping("/history/{eventId}")
- src/main/java/com/hyrrapp/modules/eventbus/EventBusController.java:L51 — @GetMapping("/history/{eventId}/triggers")
- src/main/java/com/hyrrapp/modules/eventbus/EventBusController.java:L59 — @GetMapping("/summary")

Frontend candidates:

- No matching source evidence found by this inventory scan.

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as eventbus controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
