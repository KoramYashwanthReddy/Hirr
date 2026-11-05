# Module 30 — API and Administrative UI

## 1. Overview

Module 30 provides both a robust RESTful API layer and a dedicated administrative frontend component for company owners and administrators. In accordance with HirrApp architecture standards, the frontend is built entirely using **vanilla JavaScript (ES6+), HTML5 semantic markup, and modern CSS3**—completely avoiding third-party SPA frameworks (React, Angular, Vue).

The administrative component is located at:
`frontend/app/company-owner/business/subscription-billing/subscription-policies.js`

---

## 2. Administrative UI Features & Workflow

The policy management interface provides a three-tab view embedded within the Company Subscription & Billing settings:

```
+-----------------------------------------------------------------------------------------+
|  Subscription Policies & Feature Eligibility                                            |
+-----------------------------------------------------------------------------------------+
|  [ Feature Eligibility ]   [ Company Overrides ]   [ Policy Audit Log ]                 |
+-----------------------------------------------------------------------------------------+
|  Current Plan: Professional (Active)  |  Plan Version: 2  |  Expires: 2026-11-30        |
+-----------------------------------------------------------------------------------------+
|  Canonical Recruitment Capabilities                                                     |
|  -------------------------------------------------------------------------------------  |
|  Feature Key                  | Plan Status  | Company Override | Effective Eligibility |
|  -----------------------------+--------------+------------------+---------------------- |
|  APPLICATION_PIPELINE         | Entitled     | None             | Active (Enabled)      |
|  ADVANCED_SCREENING           | Entitled     | Disabled (Admin) | Inactive (Suppressed) |
|  INTERVIEW_SCHEDULING         | Entitled     | None             | Active (Enabled)      |
|  INTERVIEW_SCORECARDS         | Entitled     | None             | Active (Enabled)      |
|  HIRING_DECISION_WORKFLOW     | Entitled     | None             | Active (Enabled)      |
|  OFFER_MANAGEMENT             | Not In Plan  | N/A              | Inactive (Upgrade Req)|
|  CANDIDATE_MESSAGING          | Entitled     | None             | Active (Enabled)      |
|  RECRUITMENT_ANALYTICS        | Entitled     | None             | Active (Enabled)      |
+-----------------------------------------------------------------------------------------+
|  [ + Add / Edit Company Policy Override ]                                                |
+-----------------------------------------------------------------------------------------+
```

### Key UI Capabilities
1. **Live Eligibility Matrix**: Real-time inspection of the 8 canonical recruitment features, displaying plan entitlement, company override status, and effective availability.
2. **Override Management Modal**: Dialog for adding or updating overrides. If an administrator attempts to enable an override for an unentitled feature (e.g. `OFFER_MANAGEMENT` on a Starter plan), the UI disables the toggle and displays an explanatory badge.
3. **Audit History Log**: Chronological table showing historical changes, who performed them, previous vs. new values, and stated business justifications.
4. **WCAG 2.1 AA Accessibility**: High-contrast indicators, accessible focus management, keyboard navigation (Escape to close modals, Tab trapping), and screen-reader `aria-*` tags.

---

## 3. Frontend Architecture & Vanilla JS Implementation

The script uses a self-contained module pattern:

```javascript
// frontend/app/company-owner/business/subscription-billing/subscription-policies.js
(function () {
    'use strict';

    const API_BASE = '/api/v1/billing/policies';
    let currentCompanyId = null;

    function init(companyId) {
        currentCompanyId = companyId;
        renderTabs();
        loadEligibilitySummary();
    }

    async function loadEligibilitySummary() {
        try {
            const resp = await fetch(`${API_BASE}/companies/${currentCompanyId}/eligibility`, {
                headers: { 'Authorization': `Bearer ${getAuthToken()}` }
            });
            if (!resp.ok) throw new Error('Failed to load eligibility');
            const data = await resp.json();
            renderEligibilityTable(data);
        } catch (err) {
            showToast(err.message, 'error');
        }
    }

    async function saveOverride(featureKey, policyCategory, enabled, reason) {
        const payload = { featureKey, policyCategory, enabled, reason };
        const resp = await fetch(`${API_BASE}/companies/${currentCompanyId}/overrides`, {
            method: 'PUT',
            headers: {
                'Content-Type': 'application/json',
                'Authorization': `Bearer ${getAuthToken()}`
            },
            body: JSON.stringify(payload)
        });
        if (resp.status === 403) {
            showToast('Cannot enable an override for a feature not entitled by your plan', 'error');
            return;
        }
        showToast('Policy override saved successfully', 'success');
        loadEligibilitySummary();
    }

    // Expose to window for integration with parent settings dashboard
    window.SubscriptionPoliciesComponent = { init };
})();
```

---

## 4. API Endpoints Reference

| HTTP Method | URI | Description | Auth Required |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/billing/policies/evaluate` | Evaluates a single policy request against the 5-tier hierarchy. | Yes (`MEMBER`+) |
| `GET` | `/api/v1/billing/policies/companies/{companyId}/eligibility` | Fetches aggregated eligibility summary for all 8 canonical features. | Yes (`MEMBER`+) |
| `GET` | `/api/v1/billing/policies/companies/{companyId}/overrides` | Lists all active company policy overrides. | Yes (`ADMIN`+) |
| `PUT` | `/api/v1/billing/policies/companies/{companyId}/overrides` | Sets or updates a company override rule. | Yes (`ADMIN`+) |
| `DELETE` | `/api/v1/billing/policies/companies/{companyId}/overrides/{featureKey}` | Deletes an override rule. | Yes (`ADMIN`+) |
| `GET` | `/api/v1/billing/policies/companies/{companyId}/audits` | Retrieves chronological audit trail of override changes. | Yes (`OWNER`+) |

