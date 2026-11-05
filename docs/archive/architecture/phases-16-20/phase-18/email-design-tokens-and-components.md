# Module 18 — Email Design Tokens & Reusable Components

## 1. Centralized Design Tokens (`EmailDesignTokens.java`)

All visual primitives are defined in [`EmailDesignTokens`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/email/EmailDesignTokens.java) and exposed for administrative inspection via `GET /api/v1/admin/email-design-system/tokens`.

### Color & Contrast Token Table (WCAG 2.1 AA Verified)

| Semantic Token | Hex Value | Paired Surface | Calculated Contrast Ratio | WCAG 2.1 Threshold | Status |
|---|---|---|---|---|---|
| `COLOR_HEADER_TEXT` | `#0F172A` | `#FFFFFF` (`COLOR_SURFACE_BG`) | **17.85 : 1** | 4.5 : 1 (AA) / 7.0 : 1 (AAA) | Verified |
| `COLOR_BODY_TEXT` | `#1E293B` | `#FFFFFF` (`COLOR_SURFACE_BG`) | **15.38 : 1** | 4.5 : 1 (AA) / 7.0 : 1 (AAA) | Verified |
| `COLOR_MUTED_TEXT` | `#475569` | `#FFFFFF` (`COLOR_SURFACE_BG`) | **7.58 : 1** | 4.5 : 1 (AA) / 7.0 : 1 (AAA) | Verified |
| `COLOR_PRIMARY_CTA_TEXT` | `#FFFFFF` | `#1D4ED8` (`COLOR_PRIMARY_CTA_BG`) | **6.70 : 1** | 4.5 : 1 (AA) | Verified |
| `COLOR_LINK_TEXT` | `#1D4ED8` | `#FFFFFF` (`COLOR_SURFACE_BG`) | **6.70 : 1** | 4.5 : 1 (AA) | Verified |
| `COLOR_SUCCESS_TEXT` | `#065F46` | `#ECFDF5` (`COLOR_SUCCESS_BG`) | **7.36 : 1** | 4.5 : 1 (AA) | Verified |
| `COLOR_WARNING_TEXT` | `#92400E` | `#FFFBEB` (`COLOR_WARNING_BG`) | **6.53 : 1** | 4.5 : 1 (AA) | Verified |
| `COLOR_DANGER_TEXT` | `#991B1B` | `#FEF2F2` (`COLOR_DANGER_BG`) | **7.33 : 1** | 4.5 : 1 (AA) | Verified |
| `COLOR_INFO_TEXT` | `#1E40AF` | `#EFF6FF` (`COLOR_INFO_BG`) | **7.77 : 1** | 4.5 : 1 (AA) | Verified |

### Typography & Layout Scale
- **Sans-Serif Font Stack**: `-apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif`
- **Monospace Font Stack**: `ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, 'Liberation Mono', 'Courier New', monospace`
- **Max Container Width**: `600px` fluid table container with `100%` outer wrapper table (`role="presentation"`).
- **Spacing Scale**: `SPACE_XS` (`4px`), `SPACE_SM` (`8px`), `SPACE_MD` (`16px`), `SPACE_LG` (`24px`), `SPACE_XL` (`32px`).

---

## 2. Reusable Component Catalog

1. **`shell-container`**: HTML5 `<!DOCTYPE html><html lang="..." dir="...">` shell with viewport meta, hidden preheader block (`&#847; &zwnj; &nbsp;`), and `600px` centered presentation table.
2. **`brand-header`**: Image-independent typographic `HirrApp` wordmark header that remains readable when email clients block remote images by default.
3. **`status-badge`**: Non-color-only semantic badge pairing explicit symbol prefix (`[OK]`, `[ALERT]`, `[CRITICAL]`, `[INFO]`) with localized/contextual status text.
4. **`heading-block` & `body-copy`**: Semantic `<h1>` (`20px`/`28px`) and `<p>` (`15px`/`24px`) blocks with explicit direction-aware alignment.
5. **`metadata-panel`**: Nested `role="presentation"` key-value summary table (`#F1F5F9` background, `#E2E8F0` border) for structured context (company, role, stage, reference ID, localized timestamp).
6. **`primary-cta-button`**: Table-based email-safe button (`bgcolor="#1D4ED8"`, inline padding, `border-radius:6px`) paired with an explicit visible fallback URL paragraph for clients that strip button styling.
7. **`secondary-link`**: Underlined high-contrast secondary action link (`#1D4ED8`).
8. **`security-callout`**: High-visibility callout panel (`[SECURITY]`) for essential compliance and security alerts.
9. **`purpose-aware-footer`**: Automatically includes preference management and unsubscribe links on `RECRUITMENT_TRANSACTIONAL`, `SCHEDULE_AND_REMINDER`, `VERIFICATION_WORKFLOW`, and `OPTIONAL_GENERAL_AND_SOCIAL` emails while omitting unsubscribe links on `ESSENTIAL_SECURITY_AND_COMPLIANCE` emails.

