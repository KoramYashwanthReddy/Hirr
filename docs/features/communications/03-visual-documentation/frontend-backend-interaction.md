# communications frontend/backend evidence

Mapping declarations:

- src/main/java/com/hyrrapp/modules/communications/controller/AdminCommunicationsController.java:L19 — @RequestMapping({"/api/admin/communications", "/api/app/admin/communications"})
- src/main/java/com/hyrrapp/modules/communications/controller/AdminCommunicationsController.java:L25 — @GetMapping("/stats")
- src/main/java/com/hyrrapp/modules/communications/controller/AdminCommunicationsController.java:L31 — @GetMapping("/messages")
- src/main/java/com/hyrrapp/modules/communications/controller/AdminCommunicationsController.java:L40 — @GetMapping("/messages/{id}")
- src/main/java/com/hyrrapp/modules/communications/controller/AdminCommunicationsController.java:L46 — @PostMapping("/messages")
- src/main/java/com/hyrrapp/modules/communications/controller/AdminCommunicationsController.java:L52 — @PostMapping("/announcement")
- src/main/java/com/hyrrapp/modules/communications/controller/AdminCommunicationsController.java:L58 — @PatchMapping("/messages/{id}/read")
- src/main/java/com/hyrrapp/modules/communications/controller/AdminCommunicationsController.java:L66 — @DeleteMapping("/messages/{id}")
- src/main/java/com/hyrrapp/modules/communications/controller/AdminCommunicationsController.java:L72 — @PostMapping("/messages/bulk-read")
- src/main/java/com/hyrrapp/modules/communications/controller/AdminCommunicationsController.java:L78 — @PostMapping("/messages/bulk-delete")
- src/main/java/com/hyrrapp/modules/communications/controller/AdminCommunicationsController.java:L84 — @GetMapping("/settings")
- src/main/java/com/hyrrapp/modules/communications/controller/AdminCommunicationsController.java:L90 — @PutMapping("/settings")

Frontend candidates:

- frontend\app\admin\communications\api.js
- frontend\app\admin\communications\index.html
- frontend\app\admin\communications\script.js
- frontend\app\admin\communications\style.css
- frontend\app\incident-communications\dashboard.api.js
- frontend\app\incident-communications\dashboard.css
- frontend\app\incident-communications\dashboard.html
- frontend\app\incident-communications\dashboard.js
- frontend\app\incident-communications\status.css
- frontend\app\incident-communications\status.html
- frontend\app\incident-communications\status.js
- frontend\app\recruiter\communications\communications.api.js
- frontend\app\recruiter\communications\communications.css
- frontend\app\recruiter\communications\communications.html
- frontend\app\recruiter\communications\communications.js
- frontend\app\superadmin\communications\api.js
- frontend\app\superadmin\communications\index.html
- frontend\app\superadmin\communications\script.js
- frontend\app\superadmin\communications\style.css
- frontend\app\user\candidate-communications.api.js

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as communications controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
