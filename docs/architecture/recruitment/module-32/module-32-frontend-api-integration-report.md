# Module 32: Frontend API Integration Report

## 1. Frontend Architecture Audit
HirrApp's frontend is architected using Vanilla HTML5, CSS3, and modern ECMAScript without third-party heavyweight single-page application frameworks. API communication occurs via the browser's standard `fetch()` API.

All frontend scripts interact through consistent API client modules located under `src/main/resources/static/app/`:
- `user/candidate-offers.api.js` (Module 26)
- `user/candidate-pre-hire.api.js` (Module 27)
- `user/candidate-communications.api.js` (Module 28)
- `recruiter/offer-delivery.api.js` (Module 26)
- `recruiter/pre-hire-verification.api.js` (Module 27)
- `recruiter/calendar-sync.api.js` (Module 22)

---

## 2. Token Lifecycle & Session Handling in Frontend Clients

### 2.1 Storage & Authorization Header Attachment
- Access tokens are stored in `sessionStorage` or managed in memory to prevent cross-tab leakage.
- Every API request attaches the JWT via standard bearer authorization:
  ```javascript
  const headers = {
      'Content-Type': 'application/json',
      'Authorization': `Bearer ${getAccessToken()}`,
      'X-Request-ID': generateUUID()
  };
  ```
- **Zero Secrets in Frontend:** Service credentials, HMAC signing keys, and internal service tokens are strictly confined to backend properties and environment variables. The frontend never possesses internal secrets.

### 2.2 Handling Authentication Failures (HTTP 401 & 403)
- If an API returns HTTP `401 Unauthorized`:
  1. The client intercepts the response before resolving.
  2. If a refresh token is present, an asynchronous call to `/api/auth/refresh` is attempted.
  3. If refresh succeeds, the original request is retried once with the fresh token.
  4. If refresh fails or token is revoked, the client clears local session data and redirects to `/login.html?expired=true`.
- If an API returns HTTP `403 Forbidden`:
  1. The client displays a friendly notification: *"You do not have permission to perform this action."*
  2. The client does NOT retry the request automatically.

---

## 3. UI Boundary Verification
- Client-side checks (e.g. `hasRole('RECRUITER')`) are used exclusively to control visual elements (such as showing/hiding navigation tabs).
- The client-side code never acts as the security boundary. If an unauthorized user inspects network calls and manually issues a `POST /api/recruitment/offers`, the server-side Spring Security filter chain immediately terminates the request with HTTP 403.

