# Web Application Security & Defensive Headers Review

## 1. Security Headers Configuration
The Spring Security filter chain configures defensive HTTP response headers:

| Header Name | Configured Value | Purpose |
|---|---|---|
| `X-Content-Type-Options` | `nosniff` | Prevents MIME-type sniffing attacks |
| `X-Frame-Options` | `DENY` | Mitigates clickjacking attacks |
| `X-XSS-Protection` | `1; mode=block` | Enables legacy browser XSS filters |
| `Strict-Transport-Security` | `max-age=31536000; includeSubDomains` | Enforces HTTPS connections |
| `Cache-Control` | `no-cache, no-store, max-age=0, must-revalidate` | Prevents sensitive PII caching on proxies |
| `Content-Security-Policy` | `default-src 'self'; frame-ancestors 'none';` | Restricts resource loading |

---

## 2. Cross-Origin Resource Sharing (CORS) Policy
- Allowed origins are restricted to configured environment domains (`app.hyrrapp.com`, `admin.hyrrapp.com`).
- Local development origins (`localhost:3000`, `localhost:5173`) are active only under the `dev` profile.
- Allowed methods: `GET, POST, PUT, PATCH, DELETE, OPTIONS`.
- Allowed headers: `Authorization, Content-Type, X-Requested-With, X-Company-ID`.

---

## 3. Error Handling & Information Leakage Prevention
`GlobalExceptionHandler` captures all unhandled exceptions, sanitizing stack traces and database internal details:
- Standardized error envelope: `ErrorResponse(timestamp, status, error, message, path)`.
- Explicit handling for `ResponseStatusException` ensures proper HTTP status translation (e.g. 403 Forbidden) without leaking internal 500 error traces.\n