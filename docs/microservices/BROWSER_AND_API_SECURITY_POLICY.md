# BROWSER AND API SECURITY POLICY
## CORS, CSRF, Security Headers, and Input Validation Standards

**Project:** HirrApp Enterprise Talent Platform  
**Phase:** Phase E — Observability, Resilience & Runtime Security  
**Module:** 26 of 50  
**Status:** PASS  

---

## 1. Browser Security Directives

HirrApp configures comprehensive HTTP response headers in `SecurityConfig.java`:
- **Content-Security-Policy (CSP):** `default-src 'self'; script-src 'self' 'unsafe-inline' https:; style-src 'self' 'unsafe-inline' https:; img-src 'self' data: https:; font-src 'self' https: data:; frame-ancestors 'none'; connect-src 'self' https:;`
- **X-Frame-Options:** `DENY` (blocks all clickjacking and iframe embedding).
- **X-Content-Type-Options:** `nosniff` (prevents MIME-type confusion attacks).
- **Referrer-Policy:** `strict-origin-when-cross-origin`.
- **Cache-Control:** Disables caching for sensitive API responses.

---

## 2. CORS and CSRF Analysis

1. **CORS Policy:** Allowed origins are strictly externalized via `${CORS_ALLOWED_ORIGINS}`. Wildcards (`*`) are never combined with `allowCredentials=true`.
2. **CSRF Analysis:** Stateless REST APIs using `Authorization: Bearer <JWT>` header are not vulnerable to standard browser CSRF because browsers do not attach `Authorization` headers cross-origin. Therefore, `http.csrf().disable()` is safe and standard for this architecture.
