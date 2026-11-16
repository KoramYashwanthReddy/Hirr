# websocket frontend/backend evidence

Mapping declarations:

- No matching source evidence found by this inventory scan.

Frontend candidates:

- No matching source evidence found by this inventory scan.

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as websocket controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
