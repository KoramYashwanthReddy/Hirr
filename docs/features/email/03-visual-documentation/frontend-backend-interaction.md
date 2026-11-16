# email frontend/backend evidence

Mapping declarations:

- src/main/java/com/hyrrapp/modules/email/controller/EmailController.java:L23 — @RequestMapping("/api/emails")
- src/main/java/com/hyrrapp/modules/email/controller/EmailController.java:L38 — @GetMapping
- src/main/java/com/hyrrapp/modules/email/controller/EmailController.java:L50 — @GetMapping("/status/{status}")
- src/main/java/com/hyrrapp/modules/email/controller/EmailController.java:L63 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/email/controller/EmailController.java:L72 — @PostMapping("/{id}/retry")
- src/main/java/com/hyrrapp/modules/email/controller/EmailTemplateAdminController.java:L17 — @RequestMapping({"/api/admin/email-templates", "/api/app/admin/email-templates"})
- src/main/java/com/hyrrapp/modules/email/controller/EmailTemplateAdminController.java:L23 — @GetMapping("/preview")

Frontend candidates:

- frontend\app\admin\referral\email-screening.api.js
- frontend\app\admin\referral\email-screening.css
- frontend\app\admin\referral\email-screening.html
- frontend\app\admin\referral\email-screening.js
- frontend\app\superadmin\email-template-studio\api.js
- frontend\app\superadmin\email-template-studio\index.html
- frontend\app\superadmin\email-template-studio\script.js
- frontend\app\superadmin\email-template-studio\style.css
- frontend\app\user\settings\forms\email-addresses\email-addresses.css
- frontend\app\user\settings\forms\email-addresses\email-addresses.html
- frontend\app\user\settings\forms\email-addresses\email-addresses.js
- frontend\tests\module42-email-ticket-sync.test.mjs
- frontend\tests\referral-email-screening.test.mjs

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as email controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
