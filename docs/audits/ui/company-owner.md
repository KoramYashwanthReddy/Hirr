# Company owner UI audit

**Workspace:** `frontend/app/company-owner/`  
**Current inventory:** 150 HTML/JS/CSS/TypeScript files (39 HTML, 75 JS/TS, 36 CSS).  
**Filename-matched frontend tests:** 1 (from 192 total browser/unit UI test files). These counts do not prove execution or quality.

## Current documented UI flow

**Primary action:** Set up company, publish jobs, manage subscription and team.

```mermaid
flowchart LR
    Person[Company owner] --> Route[Workspace route]
    Route --> UI[HTML / JS UI]
    UI --> Client[Feature API client / fetch]
    Client --> API[Backend API]
    API --> State[Persisted server state]
    State --> UI
```

## UI files in workspace (first 60)

- `frontend/app/company-owner/analytics/analytics.api.js`
- `frontend/app/company-owner/analytics/analytics.css`
- `frontend/app/company-owner/analytics/analytics.html`
- `frontend/app/company-owner/analytics/analytics.js`
- `frontend/app/company-owner/audit-logs/audit-logs.api.js`
- `frontend/app/company-owner/audit-logs/audit-logs.css`
- `frontend/app/company-owner/audit-logs/audit-logs.html`
- `frontend/app/company-owner/audit-logs/audit-logs.js`
- `frontend/app/company-owner/business/bounty-policies/bounty-policies.api.js`
- `frontend/app/company-owner/business/bounty-policies/bounty-policies.css`
- `frontend/app/company-owner/business/bounty-policies/bounty-policies.html`
- `frontend/app/company-owner/business/bounty-policies/bounty-policies.js`
- `frontend/app/company-owner/business/budget-reconciliation/budget-reconciliation.api.js`
- `frontend/app/company-owner/business/budget-reconciliation/budget-reconciliation.css`
- `frontend/app/company-owner/business/budget-reconciliation/budget-reconciliation.html`
- `frontend/app/company-owner/business/budget-reconciliation/budget-reconciliation.js`
- `frontend/app/company-owner/business/campaign-budget/campaign-budget.api.js`
- `frontend/app/company-owner/business/campaign-budget/campaign-budget.css`
- `frontend/app/company-owner/business/campaign-budget/campaign-budget.html`
- `frontend/app/company-owner/business/campaign-budget/campaign-budget.js`
- `frontend/app/company-owner/business/campaign-recovery/campaign-recovery.api.js`
- `frontend/app/company-owner/business/campaign-recovery/campaign-recovery.css`
- `frontend/app/company-owner/business/campaign-recovery/campaign-recovery.html`
- `frontend/app/company-owner/business/campaign-recovery/campaign-recovery.js`
- `frontend/app/company-owner/business/contracts/contracts.api.js`
- `frontend/app/company-owner/business/contracts/contracts.css`
- `frontend/app/company-owner/business/contracts/contracts.js`
- `frontend/app/company-owner/business/contracts/index.html`
- `frontend/app/company-owner/business/exceptions/exceptions.api.js`
- `frontend/app/company-owner/business/exceptions/exceptions.css`
- `frontend/app/company-owner/business/exceptions/exceptions.js`
- `frontend/app/company-owner/business/exceptions/index.html`
- `frontend/app/company-owner/business/invoices/invoices.api.js`
- `frontend/app/company-owner/business/invoices/invoices.css`
- `frontend/app/company-owner/business/invoices/invoices.html`
- `frontend/app/company-owner/business/invoices/invoices.js`
- `frontend/app/company-owner/business/ledger/ledger.api.js`
- `frontend/app/company-owner/business/ledger/ledger.css`
- `frontend/app/company-owner/business/ledger/ledger.html`
- `frontend/app/company-owner/business/ledger/ledger.js`
- `frontend/app/company-owner/business/referral-funding/referral-funding.api.js`
- `frontend/app/company-owner/business/referral-funding/referral-funding.css`
- `frontend/app/company-owner/business/referral-funding/referral-funding.html`
- `frontend/app/company-owner/business/referral-funding/referral-funding.js`
- `frontend/app/company-owner/business/reward-distribution/reward-distribution.api.js`
- `frontend/app/company-owner/business/reward-distribution/reward-distribution.css`
- `frontend/app/company-owner/business/reward-distribution/reward-distribution.html`
- `frontend/app/company-owner/business/reward-distribution/reward-distribution.js`
- `frontend/app/company-owner/business/subscription-billing/modules/recruitment-quotas.js`
- `frontend/app/company-owner/business/subscription-billing/modules/subscription-policies.js`
- `frontend/app/company-owner/business/subscription-billing/modules/subscription-reconciliation.js`
- `frontend/app/company-owner/business/subscription-billing/subscription-billing.api.js`
- `frontend/app/company-owner/business/subscription-billing/subscription-billing.css`
- `frontend/app/company-owner/business/subscription-billing/subscription-billing.html`
- `frontend/app/company-owner/business/subscription-billing/subscription-billing.js`
- `frontend/app/company-owner/business/tax-compliance/tax-compliance.api.js`
- `frontend/app/company-owner/business/tax-compliance/tax-compliance.css`
- `frontend/app/company-owner/business/tax-compliance/tax-compliance.html`
- `frontend/app/company-owner/business/tax-compliance/tax-compliance.js`
- `frontend/app/company-owner/business/usage-limits/usage-limits.api.js`
- Plus 90 additional UI files in this workspace.

## Related test files

- `frontend/tests/company-owner-job-workspace.test.mjs`

## Improved enterprise UI flow

**Target work:** Polish verification/onboarding, job publishing, billing/entitlement clarity, team governance and recovery from provider failures.

```mermaid
flowchart LR
    Person[Company owner] --> Route[Owned route + deep-link contract]
    Route --> Access[Authenticated role and tenant context]
    Access --> Accessible[Keyboard, screen-reader, mobile states]
    Accessible --> Client[Shared transport, correlation, cancellation]
    Client --> API[Versioned API + server authorization]
    API --> Durable[Persisted workflow state]
    Durable --> UX[Confirmed success / empty / failure recovery]
    UX --> Telemetry[Privacy-safe product and reliability metrics]
    Telemetry --> Person
```

## UI acceptance work

- Trace each primary action from page entry through API request to persisted server response; show accurate loading, validation, empty, success, unauthorized, conflict, timeout, and retry states.
- Verify keyboard-only navigation, visible focus, labels, semantic landmarks, contrast, zoom/reflow, screen-reader announcements, reduced motion, mobile layouts and localization for critical journeys.
- Audit untrusted API/URL/imported content at DOM sinks; preserve backend authorization and never put long-lived/provider secrets in browser storage.
- Check direct links, refresh, logout, session expiry, role change, proxy routes, cache headers, and error pages in the selected production UI profile.
- Add real-browser tests for the persona's complete critical workflows and failure paths; record browser/tool versions and artifacts.
