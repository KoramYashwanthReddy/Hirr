# Module 32: Browser Security & HTTP Headers

## 1. Browser Security Policies
HirrApp enforces strict HTTP security headers in `SecurityConfig.java` to protect browser clients from cross-site scripting (XSS), clickjacking, MIME-sniffing, and data leakage.

---

## 2. Configured HTTP Security Headers

### 2.1 Clickjacking Protection
- **Header:** `X-Frame-Options: DENY`
- **Enforcement:** `frameOptions(frame -> frame.deny())`
- **Effect:** Completely prevents HirrApp pages from being rendered inside an `<iframe>`, `<frame>`, `<embed>`, or `<object>`, mitigating clickjacking and credential theft attacks.

### 2.2 MIME-Type Sniffing Prevention
- **Header:** `X-Content-Type-Options: nosniff`
- **Enforcement:** `contentTypeOptions(Customizer.withDefaults())`
- **Effect:** Instructs browsers not to override the declared `Content-Type` header, preventing executable script execution via malicious SVG or resume file uploads.

### 2.3 Referrer Policy
- **Header:** `Referrer-Policy: strict-origin-when-cross-origin`
- **Enforcement:** `referrerPolicy(referrer -> referrer.policy(STRICT_ORIGIN_WHEN_CROSS_ORIGIN))`
- **Effect:** Transmits the full origin and path for same-origin requests, but sends only the base domain origin for cross-origin HTTPS requests, preventing token leakage in URL query parameters.

### 2.4 Content Security Policy (CSP)
- **Policy Directive:**
  ```text
  default-src 'self'; 
  script-src 'self' 'unsafe-inline' https:; 
  style-src 'self' 'unsafe-inline' https:; 
  img-src 'self' data: https:; 
  font-src 'self' https: data:; 
  frame-ancestors 'none'; 
  connect-src 'self' https:;
  ```
- **Effect:** Restricts resource origins, enforces HTTPS for external assets, and prohibits framing.

### 2.5 Cache-Control for Sensitive Responses
- **Headers:** `Cache-Control: no-cache, no-store, max-age=0, must-revalidate`, `Pragma: no-cache`
- **Effect:** Prevents shared proxy caches or browser history from storing sensitive candidate compensation, offer documents, or verification PII.

---

## 3. Cross-Origin Resource Sharing (CORS) Policy
Configured in `SecurityConfig.corsConfigurationSource()`:
- **Allowed Origins:** Restricts origins to configured development and production domains (e.g. `http://localhost:3000`, `http://localhost:5500`, `https://app.hyrrapp.com`). Wildcards (`*`) with credentials are strictly prohibited.
- **Allowed Methods:** `GET, POST, PUT, PATCH, DELETE, OPTIONS`.
- **Allowed Headers:** `Authorization, Content-Type, X-Requested-With, Accept, Origin, X-Request-ID, X-Correlation-ID`.
- **Exposed Headers:** `Authorization, X-Request-ID, X-Correlation-ID, X-RateLimit-*`.
- **Max Age:** `3600` seconds (preflight caching).

---

## 4. CSRF Protection Analysis
- **Model:** Stateless REST API utilizing Bearer JWT tokens in the `Authorization` header.
- **CSRF Risk Evaluation:** Browsers do not automatically attach `Authorization: Bearer <token>` headers to cross-site requests (unlike ambient session cookies). Because session creation is strictly `STATELESS`, CSRF attacks are fundamentally mitigated by the token-based architecture.

