# auth frontend/backend evidence

Mapping declarations:

- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L25 — @RequestMapping
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L40 — @PostMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L47 — @PostMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L57 — @PostMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L65 — @PostMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L85 — @PostMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L96 — @PostMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L103 — @PostMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L110 — @GetMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L118 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L127 — @DeleteMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L136 — @DeleteMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L145 — @PostMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/auth/controller/DeviceTrustController.java:L18 — @RequestMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/auth/controller/DeviceTrustController.java:L24 — @GetMapping("/info")
- src/main/java/com/hyrrapp/modules/auth/controller/DeviceTrustController.java:L33 — @PostMapping("/trust")
- src/main/java/com/hyrrapp/modules/auth/controller/OAuthController.java:L15 — @RequestMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/auth/controller/OAuthController.java:L21 — @GetMapping({ "/{provider}", "/{provider}/url" })
- src/main/java/com/hyrrapp/modules/auth/controller/OAuthController.java:L28 — @GetMapping("/{provider}/callback")
- src/main/java/com/hyrrapp/modules/auth/controller/OAuthController.java:L38 — @PostMapping("/callback")
- src/main/java/com/hyrrapp/modules/auth/controller/TwoFactorController.java:L16 — @RequestMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/auth/controller/TwoFactorController.java:L26 — @PostMapping("/verify")
- src/main/java/com/hyrrapp/modules/auth/controller/TwoFactorController.java:L37 — @PostMapping("/resend")
- src/main/java/com/hyrrapp/modules/auth/controller/TwoFactorController.java:L47 — @GetMapping("/status")
- src/main/java/com/hyrrapp/modules/auth/controller/TwoFactorController.java:L58 — @PostMapping("/enable")
- src/main/java/com/hyrrapp/modules/auth/controller/TwoFactorController.java:L69 — @PostMapping("/disable")

Frontend candidates:

- frontend\app\admin\authorization-governance\api.js
- frontend\app\admin\authorization-governance\index.html
- frontend\app\admin\authorization-governance\script.js
- frontend\app\admin\authorization-governance\style.css
- frontend\app\company-admin\layout\auth-guard.js
- frontend\auth\2fa\api.js
- frontend\auth\2fa\index.html
- frontend\auth\2fa\script.js
- frontend\auth\2fa\style.css
- frontend\auth\device-trust\api.js
- frontend\auth\device-trust\index.html
- frontend\auth\device-trust\script.js
- frontend\auth\device-trust\style.css
- frontend\auth\forgot-password\api.js
- frontend\auth\forgot-password\index.html
- frontend\auth\forgot-password\script.js
- frontend\auth\forgot-password\style.css
- frontend\auth\invitation\index.html
- frontend\auth\invitation\script.js
- frontend\auth\invitation\style.css

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as auth controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
