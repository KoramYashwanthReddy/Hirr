# Module 18 — Email Design System Architecture

## 1. Executive Summary

Module 18 establishes a centralized, deterministic, accessible, localized, and security-hardened **Email Design System & Rendering Engine** (`com.hyrrapp.notification.email`) inside `services/hyrrapp-notification-service`.

Prior to Module 18, `hyrrapp-notification-service` (`EmailNotificationService.java`) generated outbound email HTML via an inline `<div>` string concatenation (`buildHtmlBody(String title, String message)`) without table-based client compatibility, semantic status badges, key-value metadata panels, localization, RTL text direction, URL validation, or structured plain-text generation. Meanwhile, the legacy monolith (`EmailTemplateServiceImpl.java`) contained critical security and determinism defects:
- Bypassed HTML escaping for any variable key ending in `html` or containing `rawContent` (`isRawHtmlKey`).
- Embedded `System.currentTimeMillis()` inside `render()` (breaking deterministic output).
- Silently stripped unresolved `{{...}}` placeholders instead of failing explicitly on missing required variables.
- Lacked URL scheme/host allowlisting and CR/LF subject header-injection checks.

Module 18 replaces the inline `EmailNotificationService.buildHtmlBody` path with [`EmailTemplateRenderingEngine`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/email/EmailTemplateRenderingEngine.java) while respecting strict microservice boundaries.

---

## 2. Service Ownership & Architectural Boundaries

| Responsibility | Owning Service / Component | Module Boundary |
|---|---|---|
| Design Tokens & WCAG Contrast Verification | `hyrrapp-notification-service` (`EmailDesignTokens`) | Module 18 |
| Template Contract Registry & Variable Validation | `hyrrapp-notification-service` (`EmailTemplateRenderingEngine`) | Module 18 |
| Context-Aware HTML/Attribute Escaping & URL Allowlisting | `hyrrapp-notification-service` (`EmailTemplateRenderingEngine`) | Module 18 |
| Localization (`en`, `es`, `fr`, `de`, `hi`, `ar` RTL) & Fallback | `hyrrapp-notification-service` (`EmailTemplateRenderingEngine`) | Module 18 |
| Purpose-Aware Footer & Secret Redaction | `hyrrapp-notification-service` (`NotificationConsentPolicyEvaluator` + `EmailTemplateRenderingEngine`) | Modules 15 & 18 |
| Policy Evaluation & Channel Selection | `hyrrapp-notification-service` (`NotificationPolicyService`) | Module 17 |
| Outbound SMTP / Simulated Dispatch & Delivery Records | `hyrrapp-notification-service` (`EmailNotificationService`) | Modules 11–18 |

---

## 3. Rendering Pipeline Architecture

```
Notification / EmailRenderRequest
       │
       ▼
[1. Template & Version Resolution]
   - Maps NotificationType -> Canonical Template ID (tpl-*-v1)
   - Rejects UNKNOWN_TEMPLATE and UNSUPPORTED_VERSION
       │
       ▼
[2. Locale & Direction Resolution]
   - Resolves exact locale -> base language -> default 'en'
   - Determines dir="ltr" vs dir="rtl" (Arabic)
       │
       ▼
[3. Variable & Security Validation]
   - Validates required variables (MISSING_REQUIRED_VARIABLE)
   - Rejects unresolved '{{...}}' tokens (INVALID_VARIABLE_VALUE)
   - Rejects raw HTML variable keys (*Html, *rawContent) (UNTRUSTED_MARKUP_REJECTED)
   - Validates Subject against CR/LF & control chars (HEADER_INJECTION_DETECTED)
   - Validates CTA/link URLs against scheme & host allowlist (UNSAFE_URL_REJECTED)
   - Redacts leaked JWTs/secrets via NotificationConsentPolicyEvaluator
       │
       ▼
[4. Component Composition & Dual-Format Output]
   - Renders accessible HTML5 table layout (600px max width, inline styles)
   - Renders structured Plain-Text alternative
   - Computes deterministic SHA-256 content digest (contentSha256)
```

