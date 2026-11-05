# Module 34 — Frontend Security and Privacy Controls

## 1. Overview
Search interfaces are common targets for Cross-Site Scripting (XSS), URL injection, credential leakage, and data exposure. Module 34 enforces strict frontend security controls aligned with HUSP backend security.

---

## 2. Key Security Safeguards

### 2.1 XSS Prevention and Safe DOM Rendering
- All text strings received from the API (queries, candidate names, job titles, headlines, company descriptions, snippets) are treated as untrusted.
- Escaped via `escapeHtml()` before insertion into DOM templates:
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
- No unsafe `eval()`, `new Function()`, or unescaped HTML concatenation is used.
- Suggestion query term highlighting tokenizes strings and escapes non-matching and matching parts safely using native `<mark>` tags.

### 2.2 Token Hygiene and Authentication Boundaries
- Authorization tokens are strictly managed via `authManager` and `storage` modules.
- Tokens are never exposed in global variables, URL parameters, console logs, or client-side crash telemetry.
- Requests pass through `HttpClient`, which validates target origins before attaching the `Authorization: Bearer <token>` header.

### 2.3 URL Sanitization and Safe Navigation
- Navigation targets returned in suggestions (`navigationPath`) or built in result cards are verified against approved application route prefixes:
  - Candidates: `/app/user/view-profile/view-profile.html?userId=...`
  - Jobs: `/app/user/job-detail/job-detail.html?id=...`
  - Companies: `/app/user/view-company/view-company.html?name=...`
  - Documents: `/app/user/search/search.html?q=...&type=DOCUMENT`
- Parameters appended to URLs are encoded using `encodeURIComponent()`.
- Protocol schemes such as `javascript:`, `data:`, or `vbscript:` are never accepted as navigation targets.

### 2.4 Error Message Sanitization
- API failures and network exceptions display generalized, friendly user messages (e.g. "We encountered an issue connecting to the search service").
- Raw backend stack traces, SQL error messages, OpenSearch internal JSON fragments, and service hostnames are strictly suppressed.

