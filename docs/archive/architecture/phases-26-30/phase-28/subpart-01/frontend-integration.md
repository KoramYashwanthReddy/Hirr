# Module 28 — Frontend Integration & Vanilla JavaScript Component

## 1. Overview

In accordance with platform architectural constraints:
- **Strictly Vanilla JavaScript, HTML5, and CSS3:** No React, Angular, Vue, or third-party web frameworks.
- **Component File:** `frontend/app/company-owner/business/subscription-billing/recruitment-quotas.js`
- **Location in Portal:** Company Owner & Recruiter Subscription & Billing dashboard.

---

## 2. Component Capabilities

The `RecruitmentQuotaManager` provides an interactive, live-updating client interface:
1. **Dynamic Quota Consumption Meters:**
   - Real-time progress bars indicating effective quota consumption (`committedUsage + activeReservedUsage`) relative to `quotaLimit`.
   - **Progress Bar Dynamic Thresholds:**
     - `< 75%`: Emerald Green (`#10b981`) — Normal capacity.
     - `75% - 90%`: Amber Warning (`#f59e0b`) — Near capacity threshold.
     - `> 90%`: Crimson Red (`#ef4444`) — Critical capacity / exhausted.
2. **Billing Cycle Reset Countdown:**
   - Visual countdown calculating remaining days until the monthly cycle resets and quotas renew.
3. **Feature Access Matrix Badges:**
   - Visual indicators displaying `✓ Active` (unlocked) or `✕ Locked` (plan upgrade required) across all canonical recruitment features.
4. **Security & Resiliency:**
   - Context-aware HTML escaping (`escapeHtml`) on all dynamic server strings to prevent Cross-Site Scripting (XSS).
   - Graceful error alert with manual retry button if the network is disconnected or the backend returns an error.
   - Periodic 60-second polling to reflect real-time usage across multi-recruiter teams.

---

## 3. DOM Integration Example

```html
<!-- Recruitment Quotas Widget Container -->
<div id="recruitment-quotas-container"></div>

<!-- Script Include -->
<script src="/app/company-owner/business/subscription-billing/recruitment-quotas.js"></script>
```

When the page loads, the component automatically bootstraps, requests `/api/v1/entitlements/enforce/usage`, and renders the complete quota card and feature matrix.

