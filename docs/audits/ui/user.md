# Candidate/user UI audit

**Workspace:** `frontend/app/user/`  
**Current inventory:** 442 HTML/JS/CSS/TypeScript files (131 HTML, 201 JS/TS, 110 CSS).  
**Filename-matched frontend tests:** 39 (from 192 total browser/unit UI test files). These counts do not prove execution or quality.

## Current documented UI flow

**Primary action:** Discover jobs, maintain profile and manage applications.

```mermaid
flowchart LR
    Person[Candidate/user] --> Route[Workspace route]
    Route --> UI[HTML / JS UI]
    UI --> Client[Feature API client / fetch]
    Client --> API[Backend API]
    API --> State[Persisted server state]
    State --> UI
```

## UI files in workspace (first 60)

- `frontend/app/user/analytics/analytics.api.js`
- `frontend/app/user/analytics/analytics.css`
- `frontend/app/user/analytics/analytics.html`
- `frontend/app/user/analytics/analytics.js`
- `frontend/app/user/analytics/index.html`
- `frontend/app/user/api.js`
- `frontend/app/user/applications/application-detail.html`
- `frontend/app/user/applications/application-detail.js`
- `frontend/app/user/applications/applications.api.js`
- `frontend/app/user/applications/applications.css`
- `frontend/app/user/applications/applications.html`
- `frontend/app/user/applications/applications.js`
- `frontend/app/user/applications/index.html`
- `frontend/app/user/billing/billing.api.js`
- `frontend/app/user/billing/billing.css`
- `frontend/app/user/billing/billing.js`
- `frontend/app/user/billing/index.html`
- `frontend/app/user/calendar/calendar.css`
- `frontend/app/user/calendar/calendar.html`
- `frontend/app/user/calendar/calendar.js`
- `frontend/app/user/candidate-communications.api.js`
- `frontend/app/user/candidate-offers.api.js`
- `frontend/app/user/candidate-pre-hire.api.js`
- `frontend/app/user/candidate-profile.api.js`
- `frontend/app/user/career-growth/career-growth.api.js`
- `frontend/app/user/career-growth/career-growth.css`
- `frontend/app/user/career-growth/career-growth.html`
- `frontend/app/user/career-growth/career-growth.js`
- `frontend/app/user/career-growth/index.html`
- `frontend/app/user/credits-wallet/credits-wallet.api.js`
- `frontend/app/user/credits-wallet/credits-wallet.css`
- `frontend/app/user/credits-wallet/credits-wallet.html`
- `frontend/app/user/credits-wallet/credits-wallet.js`
- `frontend/app/user/dashboard/candidate-recommendations.js`
- `frontend/app/user/dashboard/dashboard.api.js`
- `frontend/app/user/dashboard/dashboard.css`
- `frontend/app/user/dashboard/dashboard.html`
- `frontend/app/user/dashboard/dashboard.js`
- `frontend/app/user/dashboard/index.html`
- `frontend/app/user/help/help.css`
- `frontend/app/user/help/help.html`
- `frontend/app/user/help/help.js`
- `frontend/app/user/identity/index.html`
- `frontend/app/user/identity/script.js`
- `frontend/app/user/identity/style.css`
- `frontend/app/user/index.html`
- `frontend/app/user/interviews/index.html`
- `frontend/app/user/interviews/interviews.api.js`
- `frontend/app/user/interviews/interviews.css`
- `frontend/app/user/interviews/interviews.html`
- `frontend/app/user/interviews/interviews.js`
- `frontend/app/user/job-detail/apply-job-modal/apply-job-modal.css`
- `frontend/app/user/job-detail/apply-job-modal/apply-job-modal.js`
- `frontend/app/user/job-detail/index.html`
- `frontend/app/user/job-detail/job-detail.api.js`
- `frontend/app/user/job-detail/job-detail.css`
- `frontend/app/user/job-detail/job-detail.data.js`
- `frontend/app/user/job-detail/job-detail.html`
- `frontend/app/user/job-detail/job-detail.js`
- `frontend/app/user/job-detail/report-job-modal/report-job-modal.css`
- Plus 382 additional UI files in this workspace.

## Related test files

- `frontend/tests/admin-job-operations.test.mjs`
- `frontend/tests/candidate-credits-wallet.test.mjs`
- `frontend/tests/candidate-discovery.test.mjs`
- `frontend/tests/candidate-job-matching.test.mjs`
- `frontend/tests/company-admin-job-workspace.test.mjs`
- `frontend/tests/company-owner-job-workspace.test.mjs`
- `frontend/tests/company-profile-integration.test.mjs`
- `frontend/tests/job-authorization-security.test.mjs`
- `frontend/tests/job-collections-alerts.test.mjs`
- `frontend/tests/job-creation-form.test.mjs`
- `frontend/tests/job-details-transparency.test.mjs`
- `frontend/tests/job-freshness-completeness.test.mjs`
- `frontend/tests/job-discovery-search.test.mjs`
- `frontend/tests/job-editing-concurrency.test.mjs`
- `frontend/tests/job-lifecycle.test.mjs`
- `frontend/tests/job-poster-eligibility-verification.test.mjs`
- `frontend/tests/job-promotions-featured.test.mjs`
- `frontend/tests/job-seeker-discovery-feed.test.mjs`
- `frontend/tests/job-structured-content-screening.test.mjs`
- `frontend/tests/job-taxonomy-classification.test.mjs`
- `frontend/tests/module25-job-application.test.mjs`
- `frontend/tests/module27-job-notifications.test.mjs`
- `frontend/tests/module28-job-analytics.test.mjs`
- `frontend/tests/module30-bulk-jobs.test.mjs`
- `frontend/tests/module31-job-sharing-seo.test.mjs`
- `frontend/tests/module38-candidate-search-ux.test.mjs`
- `frontend/tests/module51-candidate-planner.test.mjs`
- `frontend/tests/module69-cross-profile.test.mjs`
- `frontend/tests/personal-profile-integration.test.mjs`
- `frontend/tests/profile-enrichment-workflow.test.mjs`
- `frontend/tests/recruiter-candidate-discovery.test.mjs`
- `frontend/tests/recruiter-candidate-search.test.mjs`
- `frontend/tests/recruiter-job-workspace.test.mjs`
- `frontend/tests/referral-application-linking.test.mjs`
- `frontend/tests/referral-campaign-jobs.test.mjs`
- `frontend/tests/resume-intelligence-candidate.test.mjs`
- `frontend/tests/resume-job-alignment.test.mjs`
- `frontend/tests/similar-candidates-and-pools.test.mjs`
- `frontend/tests/super-admin-job-operations.test.mjs`

## Improved enterprise UI flow

**Target work:** Improve search relevance, application transparency, privacy controls, mobile accessibility, resume lifecycle and reliable notifications.

```mermaid
flowchart LR
    Person[Candidate/user] --> Route[Owned route + deep-link contract]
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
