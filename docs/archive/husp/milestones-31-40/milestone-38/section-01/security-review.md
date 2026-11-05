# Module 38 — Security and Authorization Review

## 1. Security Architecture Principles
In Module 38, candidate search security is built on the fundamental principle that **frontend visibility is not a security boundary**. The frontend client provides a clean user experience, but authorization enforcement is strictly executed by backend services.

---

## 2. Authorization Boundary Enforcement
1. **Backend as Source of Truth (Module 37)**:
   - When a candidate or general user queries `POST /api/v1/search` or `GET /api/v1/search`, `SearchAuthorizationService` evaluates user roles from JWT claims.
   - If `CANDIDATE` or `DOCUMENT` domain is explicitly requested by a user lacking `RECRUITER`, `COMPANY_ADMIN`, or `ADMIN` roles, backend returns `403 FORBIDDEN` with a clear message: `"Recruiter, company admin, or administrator authorization required to search talent database"`.
   - If `ALL` is requested, the backend filters out restricted candidate documents and internal documents from the result set, returning only public jobs and company profiles.
2. **Frontend UI State Handling**:
   - The UI does not expose internal stack traces or database errors.
   - 403 Forbidden is translated into a helpful "Access Restricted" state that guides the user to open jobs or company discovery.
   - 401 Unauthorized is intercepted to present "Session Expired" with direct navigation to `/auth/login/`.

---

## 3. Cross-Site Scripting (XSS) Prevention
Search queries and search results contain untrusted strings (job titles, descriptions, candidate names, company descriptions, skill names, locations).
- All interpolated dynamic strings in HTML templates are passed through `escapeHtml()`:
  ```javascript
  function escapeHtml(str) {
      if (!str) return '';
      return String(str)
          .replace(/&/g, '&amp;')
          .replace(/</g, '&lt;')
          .replace(/>/g, '&gt;')
          .replace(/"/g, '&quot;')
          .replace(/'/g, '&#039;');
  }
  ```
- No `eval()` or un-sanitized `innerHTML` injection of raw API values.
- URL parameters constructed for navigation (`jobUrl`, `compUrl`, `profileUrl`) use `encodeURIComponent()`.

---

## 4. Privacy & Session Safeguards
- Personal search history (Module 33) is strictly scoped to the authenticated user ID (`/api/v1/search/recent`).
- Clear all search history (`DELETE /api/v1/search/recent`) ensures candidates can purge their search traces at any time.
- Single item history deletion allows granular control over recent query privacy.

