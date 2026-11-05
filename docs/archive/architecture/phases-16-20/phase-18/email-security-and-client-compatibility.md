# Module 18 — Email Security & Client Compatibility

## 1. Application Security Controls

### 1.1 Context-Aware HTML & Attribute Escaping
- All dynamic text values (`title`, `message`, `recipientName`, `preheader`, `statusBadgeLabel`, `metadataItems`, `referenceCode`) pass through `escapeHtmlText(...)` (`&`, `<`, `>`, `"`, `'`).
- All attribute values (`href`, `lang`, `dir`) pass through `escapeHtmlAttribute(...)` (additionally escaping backticks `` ` ``).
- **Elimination of Legacy Raw-HTML Bypass**: Unlike the legacy monolith (`EmailTemplateServiceImpl.isRawHtmlKey`), any variable key ending in `html` or containing `rawcontent` is explicitly rejected with `EmailRenderErrorCode.UNTRUSTED_MARKUP_REJECTED`.

### 1.2 Strict URL Scheme & Host Allowlisting
- `validateAndSanitizeUrl(...)` parses candidate URLs with `java.net.URI` and enforces:
  - Relative paths starting with a single `/` (e.g. `/candidate/interviews/88`) are resolved to `https://app.hirrapp.com/...`.
  - Protocol-relative URLs (`//evil.example.com`) are rejected.
  - Only `https` and `http` schemes are permitted; `javascript:`, `data:`, `vbscript:`, and `file:` are rejected with `UNSAFE_URL_REJECTED`.
  - Hostnames must match `hirrapp.com`, `*.hirrapp.com`, `localhost`, or `127.0.0.1`; external phishing/redirect hosts are rejected with `UNSAFE_URL_REJECTED`.

### 1.3 Subject Header-Injection Defense
- `sanitizeAndValidateSubject(...)` rejects any `\r`, `\n`, or ASCII control character (`\u0000-\u001F`, `\u007F`) with `EmailRenderErrorCode.HEADER_INJECTION_DETECTED`, preventing SMTP header injection (`Bcc:`, `Content-Type:` boundary spoofing).
- Overlong subjects are truncated cleanly at `180` characters.

### 1.4 Token & Secret Redaction
- All text fields and subjects are scrubbed through `NotificationConsentPolicyEvaluator.sanitizeSensitiveContent(...)`, replacing accidentally passed JWTs/Bearer tokens with `[REDACTED_TOKEN]` and key/secret pairs with `[REDACTED_SECRET]`.

---

## 2. Email Client Compatibility Matrix (Evidence-Grounded)

| Compatibility Dimension | Implementation Mechanism | Verification Level |
|---|---|---|
| Layout Geometry (`600px` max width) | Outer `100%` table + inner `max-width:600px` table (`role="presentation"`) | Verified via automated structural assertions |
| CSS Support Constraints | Inline CSS on every element; zero dependence on Flexbox, CSS Grid, external stylesheets, or `<script>` | Verified via automated HTML inspection |
| Button Rendering | Table-cell `bgcolor="#1D4ED8"` + inline `<a>` padding + explicit fallback URL link | Verified via automated structural assertions |
| Multipart MIME Delivery | `MimeMessageHelper.setText(plainTextBody, htmlBody)` in `EmailNotificationService` | Verified via automated tests |
| Live External Client Rendering (Outlook Desktop Windows, Gmail iOS/Android, Apple Mail) | Structural rules applied (`mso-hide:all`, table layout, `bgcolor` attributes) | **Not live-tested in external email client VMs** (documented transparently) |

