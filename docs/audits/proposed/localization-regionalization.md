# Proposed capability audit: localization and regionalization

**Status:** Customer-segment and launch-region decision. Verify current language, timezone, currency and locale handling before implementing broader localization.

## Current capability flow to verify

```mermaid
flowchart LR
    User[User locale and timezone] --> UI[Current browser copy/formatting]
    UI --> API[Date, currency and text API values]
    API --> Backend[Server persistence and notifications]
```

## Proposed enterprise flow

```mermaid
flowchart LR
    Tenant[Customer region and policy] --> Locale[Locale, language and timezone]
    Locale --> UI[Localized accessible UI]
    Locale --> Dates[Correct UTC storage / local display]
    Tenant --> Money[Currency, tax and salary rules]
    Tenant --> Privacy[Regional consent and retention policy]
    Dates --> Notice[Localized notifications and reports]
    Money --> Notice
    Privacy --> Audit[Policy version and audit evidence]
```

## To verify/build

- Define launch languages, locale fallback, translation ownership and untranslated-content monitoring.
- Store instants consistently, display in user/tenant timezone and test daylight-saving boundaries.
- Define currencies, salary ranges, tax/invoice expectations and avoid implicit conversion.
- Review region-specific privacy, accessibility, employment and retention obligations with qualified counsel.
- Acceptance: validate complete candidate/employer journeys in each supported locale with correct dates, numbers, currency and email templates.
