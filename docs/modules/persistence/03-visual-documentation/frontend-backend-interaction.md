# persistence frontend/backend evidence

Mapping declarations:

- No matching source evidence found by this inventory scan.

Frontend candidates:

- frontend\app\admin\persistence-governance\api.js
- frontend\app\admin\persistence-governance\index.html
- frontend\app\admin\persistence-governance\script.js
- frontend\app\admin\persistence-governance\style.css
- frontend\tests\data-ownership-persistence-dashboard.test.mjs

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as persistence controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
