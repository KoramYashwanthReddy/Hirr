# Module 19 — Preview & Validation Security

## 1. Authoritative Module 18 Renderer Integration

All validation and preview operations in [`EmailTemplateStudioService`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/service/EmailTemplateStudioService.java) invoke [`EmailTemplateRenderingEngine`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/email/EmailTemplateRenderingEngine.java):

- **Template & Locale Verification**: Rejects unregistered template keys (`UNKNOWN_TEMPLATE`) and unsupported locales (`UNSUPPORTED_LOCALE`).
- **XSS & Dangerous Markup Blocking**: `DANGEROUS_MARKUP_PATTERN` rejects `<script>`, `<iframe>`, `<object>`, `<embed>`, `<form>`, inline event handlers (`onerror=`, `onload=`, `onclick=`), `javascript:`, `vbscript:`, `data:text/html`, and CSS `expression(...)` across all editable fields (`UNTRUSTED_MARKUP_REJECTED`).
- **Placeholder & Variable Integrity**: Rejects unresolved `{{...}}` placeholders (`INVALID_VARIABLE_VALUE`) and raw HTML sample variable keys (`*Html`, `*rawContent`).
- **Strict URL Validation**: Calls `renderingEngine.validateAndSanitizeUrl(...)` on `primaryCtaUrl` and `secondaryLinkUrl`, rejecting non-`http(s)` schemes, protocol-relative `//` URLs, and untrusted external hosts (`UNSAFE_URL_REJECTED`).
- **Subject Header-Injection Protection**: Calls `renderingEngine.sanitizeAndValidateSubject(...)` to block `\r`, `\n`, and control characters (`HEADER_INJECTION_DETECTED`).

---

## 2. Frontend Preview Isolation & DOM XSS Prevention

1. **Isolated Sandboxed Iframe**:
   - In [`index.html`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/frontend/app/superadmin/email-template-studio/index.html) and [`script.js`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/frontend/app/superadmin/email-template-studio/script.js), HTML email previews are rendered exclusively inside `<iframe id="ets-preview-iframe" sandbox="" title="Isolated Email HTML Preview"></iframe>` via `iframe.srcdoc`.
   - With `sandbox=""` (empty attribute), the browser enforces maximum isolation: scripts cannot execute, `window.parent` and `localStorage` tokens are inaccessible (`null` opaque origin), forms cannot submit, and popups/top-navigation are blocked.
2. **Safe DOM Manipulation**:
   - All template metadata, validation diagnostics, audit records, and version diff comparisons (`compareVersions`) are rendered using `element.textContent`, preventing stored or reflected DOM XSS in the Super Admin workspace.
3. **Synthetic Sample Fixtures Only**:
   - Previews populate `EmailRenderRequest` using synthetic sample data (`Alex Rivera (Synthetic Sample)`, `ExampleCorp Talent Lab (Synthetic)`), never querying real user, candidate, or company records for preview rendering.

