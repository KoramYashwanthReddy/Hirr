# Module 18 — Localization & Accessibility

## 1. Supported Locales & Deterministic Fallback Chain

[`EmailTemplateRenderingEngine`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/email/EmailTemplateRenderingEngine.java) supports 6 built-in locales with localized chrome, greetings, section headings, CTA fallback copy, and compliance footers:
- `en` (English — Default fallback)
- `es` (Spanish)
- `fr` (French)
- `de` (German)
- `hi` (Hindi)
- `ar` (Arabic — Right-to-Left `dir="rtl"`)

### Fallback Resolution Order
1. **Exact normalized match**: e.g., `es` -> `es` (`localeFallbackApplied = false`).
2. **Base language match**: e.g., `es-MX` -> `es`, `ar-AE` -> `ar` (`localeFallbackApplied = true`).
3. **Default locale fallback**: e.g., `ja-JP` -> `en` (`localeFallbackApplied = true`).

### Locale- and Timezone-Safe Formatting
- Event timestamps (`eventTimestamp`) are formatted using `DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM).withLocale(locale).withZone(zoneId)` and append the explicit timezone identifier (e.g., `(UTC)`), never relying on the host JVM's default timezone or locale.

---

## 2. Accessibility & RTL Engineering

1. **Document Language & Reading Direction**:
   - Every rendered HTML document sets `<html lang="<resolvedLocale>" dir="ltr|rtl">`.
   - When `ar` is resolved, `dir="rtl"` is applied at the root `<html>` element and `text-align:right` is applied to table cells so headings, greetings, metadata tables, and CTAs align naturally for RTL readers.
2. **Semantic Structure & Assistive Technology Compatibility**:
   - Layout tables declare `role="presentation"` so screen readers do not announce layout cells as data tables.
   - Heading hierarchy uses semantic `<h1>` and `<p>` tags with generous line height (`1.6` / `24px` on `15px` body text).
3. **Non-Color-Only Status Communication**:
   - Every status badge and security callout pairs semantic color with an explicit text symbol (`[OK]`, `[ALERT]`, `[CRITICAL]`, `[INFO]`, `[SECURITY]`).
4. **Images-Off Resilience**:
   - The brand header uses styled text (`HirrApp`) rather than an external image logo, and the primary CTA button uses a background-colored `<td>` (`bgcolor="#1D4ED8"`) plus a visible plain-URL fallback link below the button.

