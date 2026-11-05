# HUSP Module 76 — Security, Privacy, and Multi-Tenancy

### 1. Overview

Search suggestions and query assistance touch user input before search execution. The system strictly enforces multi-tenant boundaries, privacy protection, and input sanitization across every layer.

---

### 2. Multi-Tenant Isolation

1. **Recent Query Isolation**:
   - `SearchHistoryService` queries filter strictly by `userId` and `tenantId` extracted from the validated `UserPrincipal` / `SearchPrincipal`.
   - Cross-tenant queries are structurally impossible at the repository layer.
   - Unauthenticated / anonymous users are never exposed to recent search queries.
2. **Preference Isolation**:
   - User search preferences (preferred locations, skills, boost weights) are strictly scoped to the authenticated user ID.

---

### 3. Data Privacy and Sensitive Attribute Redaction

1. **No Candidate Personal Data in Suggestions**:
   - Suggestions surface canonical taxonomy entries (Skills, Roles, Cities) and generic dynamic filter names.
   - PII (candidate full names, emails, phone numbers, exact salaries) is never indexed or surfaced in suggestions.
2. **Deterministic Output**:
   - Suggestion ranking uses static weights and canonical matches. No statistical learning from private user searches can leak sensitive search terms across tenants.

---

### 4. Injection & XSS Defense

1. **HTML Sanitization**:
   - All suggestion text rendered into HTML templates is sanitized via `escapeHtml()` prior to DOM injection.
   - Highlight markup uses strictly controlled `<mark>` tags generated on the server side or safely sanitized on the client.
2. **Regex Injection Safeguards**:
   - User inputs used in client-side regex matching are escaped via `Pattern.quote` or character stripping (`replaceAll("[^a-zA-Z0-9-]", "")`).

