# identity frontend/backend evidence

Mapping declarations:

- src/main/java/com/hyrrapp/modules/identity/controller/IdentityController.java:L17 — @GetMapping("/providers")
- src/main/java/com/hyrrapp/modules/identity/controller/IdentityController.java:L20 — @GetMapping("/companies/{companyId}/providers")
- src/main/java/com/hyrrapp/modules/identity/controller/IdentityController.java:L23 — @PutMapping("/providers")
- src/main/java/com/hyrrapp/modules/identity/controller/IdentityController.java:L26 — @GetMapping("/providers/{providerId}/authorize")
- src/main/java/com/hyrrapp/modules/identity/controller/IdentityController.java:L29 — @GetMapping("/providers/{providerId}/callback")
- src/main/java/com/hyrrapp/modules/identity/controller/IdentityController.java:L32 — @GetMapping("/linked")
- src/main/java/com/hyrrapp/modules/identity/controller/IdentityController.java:L35 — @DeleteMapping("/linked/{identityId}")

Frontend candidates:

- frontend\app\admin\referral\identity.api.js
- frontend\app\admin\referral\identity.css
- frontend\app\admin\referral\identity.html
- frontend\app\admin\referral\identity.js
- frontend\app\admin\support-identity\api.js
- frontend\app\admin\support-identity\index.html
- frontend\app\admin\support-identity\script.js
- frontend\app\admin\support-identity\style.css
- frontend\app\support-identity-security\identity-security.api.js
- frontend\app\support-identity-security\identity-security.css
- frontend\app\support-identity-security\identity-security.html
- frontend\app\support-identity-security\identity-security.js
- frontend\app\support-identity-security\index.html
- frontend\app\user\identity\index.html
- frontend\app\user\identity\script.js
- frontend\app\user\identity\style.css
- frontend\tests\module122-identity-security.test.mjs
- frontend\tests\module133-sso-identity-federation.test.mjs
- frontend\tests\module44-cross-channel-identity-sync.test.mjs
- frontend\tests\referral-identity.test.mjs

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as identity controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
